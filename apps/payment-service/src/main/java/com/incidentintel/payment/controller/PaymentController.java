package com.incidentintel.payment.controller;

import com.incidentintel.payment.entity.Payment;
import com.incidentintel.payment.service.PaymentService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public Payment processPayment(
            @RequestParam Long orderId,
            @RequestParam BigDecimal amount,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {

        return paymentService.processPayment(
                orderId,
                amount,
                idempotencyKey
        );
    }

    @GetMapping("/by-idempotency-key/{idempotencyKey}")
    public ResponseEntity<Payment> getPaymentByIdempotencyKey(
            @PathVariable String idempotencyKey) {

        return ResponseEntity.ok(
                paymentService.findByIdempotencyKey(idempotencyKey)
        );
    }
}