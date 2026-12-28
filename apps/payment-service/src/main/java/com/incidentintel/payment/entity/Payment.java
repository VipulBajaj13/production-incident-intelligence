package com.incidentintel.payment.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(
        name = "payments",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_payment_order_attempt",
                        columnNames = {"order_id", "attempt_number"}
                ),
                @UniqueConstraint(
                        name = "uk_payment_idempotency_key",
                        columnNames = {"idempotency_key"}
                )
        }
)
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long orderId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false)
    private Integer attemptNumber;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;

    protected Payment() {}

    public Payment(
            Long orderId,
            BigDecimal amount,
            String status,
            Integer attemptNumber,
            String idempotencyKey) {

        this.orderId = orderId;
        this.amount = amount;
        this.status = status;
        this.attemptNumber = attemptNumber;
        this.idempotencyKey = idempotencyKey;
    }

    public Long getId() {
        return id;
    }

    public Long getOrderId() {
        return orderId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getStatus() {
        return status;
    }

    public Integer getAttemptNumber() {
        return attemptNumber;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}