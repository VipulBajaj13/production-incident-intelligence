
package com.incidentintel.payment.service;

import com.incidentintel.payment.entity.Payment;
import com.incidentintel.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;

    public PaymentService(PaymentRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    @Transactional
    public Payment processPayment(Long orderId, BigDecimal amount) {

        String status;

        // Simulated payment processing
        if (amount.compareTo(BigDecimal.ZERO) > 0) {
            status = "SUCCESS";
        } else {
            status = "FAILED";
        }

        Payment payment = new Payment(orderId, amount, status);

        return paymentRepository.save(payment);
    }
}
