package com.incidentintel.order.controller;

import com.incidentintel.order.dto.CreateOrderRequest;
import com.incidentintel.order.entity.Order;
import com.incidentintel.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public Order createOrder(
            @Valid @RequestBody CreateOrderRequest request) {

        return orderService.createOrder(
                request.getProductId(),
                request.getQuantity(),
                request.getAmount()
        );
    }

    @PostMapping("/{orderId}/reconcile-payment")
    public Order reconcilePayment(@PathVariable Long orderId) {
        return orderService.reconcilePayment(orderId);
    }

    @PostMapping("/{orderId}/retry-compensation")
    public Order retryCompensation(@PathVariable Long orderId) {
        return orderService.retryCompensation(orderId);
    }
}
