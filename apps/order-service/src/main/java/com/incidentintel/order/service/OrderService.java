package com.incidentintel.order.service;

import com.incidentintel.order.dto.InventoryReservationResponse;
import com.incidentintel.order.dto.PaymentResponse;
import com.incidentintel.order.entity.Order;
import com.incidentintel.order.entity.OrderStatus;
import com.incidentintel.order.repository.OrderRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final RestClient restClient;
    private final String inventoryUrl;
    private final String paymentUrl;
    private final boolean simulatePaymentResponseLost;
    private final boolean simulateInventoryReleaseFailure;

    public OrderService(
            OrderRepository orderRepository,
            RestClient restClient,
            @Value("${services.inventory.url}") String inventoryUrl,
            @Value("${services.payment.url}") String paymentUrl,
            @Value("${simulation.payment-response-lost:false}") boolean simulatePaymentResponseLost,
            @Value("${simulation.inventory-release-failure:false}") boolean simulateInventoryReleaseFailure){

        this.orderRepository = orderRepository;
        this.restClient = restClient;
        this.inventoryUrl = inventoryUrl;
        this.paymentUrl = paymentUrl;
        this.simulatePaymentResponseLost = simulatePaymentResponseLost;
        this.simulateInventoryReleaseFailure = simulateInventoryReleaseFailure;
    }

    public Order createOrder(
            Long productId,
            Integer quantity,
            BigDecimal amount) {

        // 1. Create order
        Order order = new Order(
                productId,
                quantity,
                amount,
                "PENDING"
        );

        orderRepository.save(order);

        // 2. Reserve inventory
        InventoryReservationResponse inventoryResponse;

        try {
            inventoryResponse = restClient.post()
                    .uri(inventoryUrl +
                                    "/inventory/reserve?orderId={orderId}&productId={productId}&quantity={quantity}",
                            order.getId(), productId, quantity)
                    .retrieve()
                    .body(InventoryReservationResponse.class);

        } catch (HttpClientErrorException.Conflict ex) {

            order.setStatus("FAILED");
            return orderRepository.save(order);
        } catch (RestClientException ex) {

            // We don't know whether inventory reservation succeeded.
            order.setStatus(OrderStatus.INVENTORY_UNKNOWN.name());
            return orderRepository.save(order);
        }

        // 3. Persist inventory reservation state.
        order.setStatus(OrderStatus.INVENTORY_RESERVED.name());
        orderRepository.save(order);

        // 4.Generate an idempotency key for this payment attempt.
        String idempotencyKey = UUID.randomUUID().toString();

        // Persist it BEFORE calling Payment Service.
        order.setPaymentIdempotencyKey(idempotencyKey);
        order.setStatus(OrderStatus.PAYMENT_PENDING.name());
        orderRepository.save(order);

        // 5. Call Payment Service.
        PaymentResponse paymentResponse;

        try {

            paymentResponse = restClient.post()
                    .uri(
                            paymentUrl +
                                    "/payments?orderId={orderId}&amount={amount}",
                            order.getId(),
                            amount
                    )
                    .header("Idempotency-Key", idempotencyKey)
                    .retrieve()
                    .body(PaymentResponse.class);

        } catch (RestClientException ex) {

            // Payment may have succeeded even though we did not receive
            // its response. Never release inventory here.
            order.setStatus(OrderStatus.PAYMENT_UNKNOWN.name());

            return orderRepository.save(order);
        }

        if (simulatePaymentResponseLost) {
            order.setStatus(OrderStatus.PAYMENT_UNKNOWN.name());
            return orderRepository.save(order);
        }

        // 6. Handle the payment result.
        if (paymentResponse == null ||
                paymentResponse.getStatus() == null) {

            order.setStatus(OrderStatus.PAYMENT_UNKNOWN.name());

            return orderRepository.save(order);
        }

        if ("SUCCESS".equals(paymentResponse.getStatus())) {

            order.setStatus(OrderStatus.CONFIRMED.name());

            return orderRepository.save(order);
        }

        if ("FAILED".equals(paymentResponse.getStatus())) {

            return compensateInventory(order);
        }

        // Any unrecognized payment status is treated as uncertain.
        order.setStatus(OrderStatus.PAYMENT_UNKNOWN.name());

        return orderRepository.save(order);
    }

    private Order compensateInventory(Order order) {

        // Persist the need for compensation before calling Inventory.
        order.setStatus(OrderStatus.COMPENSATION_REQUIRED.name());
        orderRepository.save(order);

        if (simulateInventoryReleaseFailure) {
            return orderRepository.save(order);
        }

        try {

            restClient.post()
                    .uri(
                            inventoryUrl +
                                    "/inventory/release?orderId={orderId}",
                            order.getId()
                    )
                    .retrieve()
                    .toBodilessEntity();

            // Only mark FAILED after inventory release succeeds.
            order.setStatus(OrderStatus.FAILED.name());

        } catch (RestClientException ex) {

            // Leave this state for a recovery process to retry.
            order.setStatus(OrderStatus.COMPENSATION_REQUIRED.name());
        }

        return orderRepository.save(order);
    }

    public Order reconcilePayment(Long orderId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Order not found: " + orderId)
                );

        if (!OrderStatus.PAYMENT_UNKNOWN.name().equals(order.getStatus())) {
            throw new IllegalStateException(
                    "Order is not in PAYMENT_UNKNOWN state"
            );
        }

        String idempotencyKey = order.getPaymentIdempotencyKey();

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalStateException(
                    "Payment idempotency key is missing"
            );
        }

        PaymentResponse paymentResponse;

        try {

            paymentResponse = restClient.get()
                    .uri(
                            paymentUrl +
                                    "/payments/by-idempotency-key/{key}",
                            idempotencyKey
                    )
                    .retrieve()
                    .body(PaymentResponse.class);

        } catch (HttpClientErrorException.NotFound ex) {

            // No committed payment exists yet.
            // Retry the SAME payment request with the SAME key.
            try {

                paymentResponse = restClient.post()
                        .uri(
                                paymentUrl +
                                        "/payments?orderId={orderId}&amount={amount}",
                                order.getId(),
                                order.getAmount()
                        )
                        .header("Idempotency-Key", idempotencyKey)
                        .retrieve()
                        .body(PaymentResponse.class);

            } catch (RestClientException retryException) {

                // Still uncertain. Do not release inventory.
                return order;
            }

        } catch (RestClientException ex) {

            // Payment Service is unavailable. Retry reconciliation later.
            return order;
        }

        if (paymentResponse == null ||
                paymentResponse.getStatus() == null) {
            return order;
        }

        if ("SUCCESS".equals(paymentResponse.getStatus())) {

            order.setStatus(OrderStatus.CONFIRMED.name());

            return orderRepository.save(order);
        }

        if ("FAILED".equals(paymentResponse.getStatus())) {

            return compensateInventory(order);
        }

        return order;
    }

    public Order retryCompensation(Long orderId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Order not found: " + orderId)
                );

        if (!OrderStatus.COMPENSATION_REQUIRED.name()
                .equals(order.getStatus())) {

            throw new IllegalStateException(
                    "Order is not in COMPENSATION_REQUIRED state"
            );
        }

        return compensateInventory(order);
    }
}
