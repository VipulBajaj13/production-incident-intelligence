package com.incidentintel.order.service;

import com.incidentintel.order.dto.InventoryReservationResponse;
import com.incidentintel.order.dto.PaymentResponse;
import com.incidentintel.order.entity.Order;
import com.incidentintel.order.repository.OrderRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final RestClient restClient;
    private final String inventoryUrl;
    private final String paymentUrl;

    public OrderService(
            OrderRepository orderRepository,
            RestClient restClient,
            @Value("${services.inventory.url}") String inventoryUrl,
            @Value("${services.payment.url}") String paymentUrl) {

        this.orderRepository = orderRepository;
        this.restClient = restClient;
        this.inventoryUrl = inventoryUrl;
        this.paymentUrl = paymentUrl;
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
                                    "/inventory/reserve?productId={productId}&quantity={quantity}",
                            productId, quantity)
                    .retrieve()
                    .body(InventoryReservationResponse.class);

        } catch (HttpClientErrorException.Conflict ex) {

            order.setStatus("FAILED");
            return orderRepository.save(order);
        }

        orderRepository.save(order);

        // Generate an idempotency key for this payment attempt.
        String idempotencyKey = UUID.randomUUID().toString();

        // Persist it BEFORE calling Payment Service.
        order.setPaymentIdempotencyKey(idempotencyKey);
        orderRepository.save(order);

        // 3. Process payment
        PaymentResponse paymentResponse = restClient.post()
                .uri(paymentUrl + "/payments?orderId={orderId}&amount={amount}",
                        order.getId(), amount)
                .header(
                        "Idempotency-Key",
                        order.getPaymentIdempotencyKey()
                )
                .retrieve()
                .body(PaymentResponse.class);

        // 4. Handle payment result
        if (paymentResponse != null &&
                "SUCCESS".equals(paymentResponse.getStatus())) {

            order.setStatus("CONFIRMED");

        } else {

            // Payment failed: compensate by releasing inventory
            restClient.post()
                    .uri(inventoryUrl +
                                    "/inventory/release?productId={productId}&quantity={quantity}",
                            productId, quantity)
                    .retrieve()
                    .toBodilessEntity();

            order.setStatus("FAILED");
        }

        return orderRepository.save(order);
    }
}
