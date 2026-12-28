package com.incidentintel.payment.repository;

import com.incidentintel.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository
        extends JpaRepository<Payment, Long> {

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    List<Payment> findByOrderIdOrderByAttemptNumberAsc(Long orderId);

    int countByOrderId(Long orderId);

    boolean existsByOrderIdAndStatus(Long orderId, String status);
}