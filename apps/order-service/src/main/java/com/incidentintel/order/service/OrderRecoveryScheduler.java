package com.incidentintel.order.service;

import com.incidentintel.order.entity.Order;
import com.incidentintel.order.entity.OrderStatus;
import com.incidentintel.order.repository.OrderRepository;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OrderRecoveryScheduler {

    private final OrderRepository orderRepository;
    private final OrderService orderService;

    public OrderRecoveryScheduler(
            OrderRepository orderRepository,
            OrderService orderService) {
        this.orderRepository = orderRepository;
        this.orderService = orderService;
    }

    @Scheduled(fixedDelay = 15000)
    public void recoverOrders() {

        for (Order order : orderRepository.findByStatus(
                OrderStatus.PAYMENT_UNKNOWN.name())) {

            try {
                orderService.reconcilePayment(order.getId());
            } catch (Exception ex) {
                // Log and continue with the next order.
            }
        }

        for (Order order : orderRepository.findByStatus(
                OrderStatus.COMPENSATION_REQUIRED.name())) {

            try {
                orderService.retryCompensation(order.getId());
            } catch (Exception ex) {
                // Log and continue with the next order.
            }
        }
    }
}