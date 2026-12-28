package com.incidentintel.payment.exception;

public class PaymentAlreadySuccessfulException
        extends RuntimeException {

    public PaymentAlreadySuccessfulException(String message) {
        super(message);
    }
}