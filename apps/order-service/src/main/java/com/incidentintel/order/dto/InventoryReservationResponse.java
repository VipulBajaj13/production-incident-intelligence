package com.incidentintel.order.dto;

public class InventoryReservationResponse {

    private boolean reserved;
    private String message;

    public InventoryReservationResponse() {
    }

    public boolean isReserved() {
        return reserved;
    }

    public void setReserved(boolean reserved) {
        this.reserved = reserved;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
