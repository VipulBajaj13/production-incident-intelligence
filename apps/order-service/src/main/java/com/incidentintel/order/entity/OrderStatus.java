package com.incidentintel.order.entity;

public enum OrderStatus {

    PENDING,

    INVENTORY_UNKNOWN,

    INVENTORY_RESERVED,

    PAYMENT_PENDING,

    PAYMENT_UNKNOWN,

    COMPENSATION_REQUIRED,

    CONFIRMED,

    FAILED
}
