package com.incidentintel.order.service;

import com.incidentintel.order.entity.Order;
import com.incidentintel.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class OrderService {

    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Transactional
    public Order createOrder(
            Long productId,
            Integer quantity,
            BigDecimal amount) {

        Order order = new Order(
                productId,
                quantity,
                amount,
                "PENDING"
        );

        return orderRepository.save(order);
    }
}
