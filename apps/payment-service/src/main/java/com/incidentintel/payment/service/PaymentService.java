
package com.incidentintel.payment.service;

import com.incidentintel.payment.entity.Payment;
import com.incidentintel.payment.exception.IdempotencyConflictException;
import com.incidentintel.payment.exception.PaymentAlreadySuccessfulException;
import com.incidentintel.payment.exception.PaymentNotFoundException;
import com.incidentintel.payment.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final boolean forceFailure;

    public PaymentService(
            PaymentRepository paymentRepository,
            @Value("${payment.simulation.force-failure:false}") boolean forceFailure) {
        this.paymentRepository = paymentRepository;
        this.forceFailure = forceFailure;
    }

    @Transactional(readOnly = true)
    public Payment findByIdempotencyKey(String idempotencyKey) {
        return paymentRepository.findByIdempotencyKey(idempotencyKey)
                .orElseThrow(() ->
                        new PaymentNotFoundException(
                                "No payment found for idempotency key: " + idempotencyKey
                        )
                );
    }

    @Transactional
    public Payment processPayment(Long orderId, BigDecimal amount, String idempotencyKey) {

        // 1. Check whether this exact request was already processed.
        var existingPayment = paymentRepository.findByIdempotencyKey(idempotencyKey);

        if (existingPayment.isPresent()) {

            Payment payment = existingPayment.get();

            // 2. Ensure the same key isn't being reused for different data.
            if (!payment.getOrderId().equals(orderId) || payment.getAmount().compareTo(amount) != 0) {

                throw new IdempotencyConflictException(
                        "Idempotency key was already used with different request data"
                );
            }

            // 3. Return the original payment.
            return payment;
        }

        // 4. Prevent a second successful payment for the same order.
        boolean alreadyPaid = paymentRepository.existsByOrderIdAndStatus(orderId, "SUCCESS");

        if (alreadyPaid) {
            throw new PaymentAlreadySuccessfulException(
                    "Payment has already succeeded for this order"
            );
        }

        // 5. Determine the next attempt number.
        int attemptNumber = paymentRepository.countByOrderId(orderId) + 1;

        // 6. Simulate the payment outcome.
        String status = forceFailure ? "FAILED" : "SUCCESS";

        // 7. Create and persist the payment attempt.
        Payment payment = new Payment(
                orderId,
                amount,
                status,
                attemptNumber,
                idempotencyKey
        );

        return paymentRepository.save(payment);
    }
}
