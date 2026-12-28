package com.incidentintel.inventory.dto;

public class InventoryReservationResponse {

    private boolean reserved;
    private String message;

    public InventoryReservationResponse() {
    }

    public InventoryReservationResponse(boolean reserved, String message) {
        this.reserved = reserved;
        this.message = message;
    }

    public boolean isReserved() {
        return reserved;
    }

    public String getMessage() {
        return message;
    }
}
