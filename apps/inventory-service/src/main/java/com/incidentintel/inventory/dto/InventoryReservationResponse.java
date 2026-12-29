package com.incidentintel.inventory.dto;

import com.incidentintel.inventory.entity.InventoryReservation;
import com.incidentintel.inventory.entity.ReservationStatus;

public record InventoryReservationResponse(
        Long orderId,
        Long productId,
        Integer quantity,
        ReservationStatus status
) {
    public static InventoryReservationResponse from(
            InventoryReservation reservation
    ) {
        return new InventoryReservationResponse(
                reservation.getOrderId(),
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus()
        );
    }
}
