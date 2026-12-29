package com.incidentintel.inventory.service;

import com.incidentintel.inventory.dto.InventoryReservationResponse;
import com.incidentintel.inventory.entity.InventoryReservation;
import com.incidentintel.inventory.entity.Product;
import com.incidentintel.inventory.entity.ReservationStatus;
import com.incidentintel.inventory.exception.InsufficientStockException;
import com.incidentintel.inventory.exception.ProductNotFoundException;
import com.incidentintel.inventory.exception.ReservationConflictException;
import com.incidentintel.inventory.exception.ReservationNotFoundException;
import com.incidentintel.inventory.repository.InventoryReservationRepository;
import com.incidentintel.inventory.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final ProductRepository productRepository;
    private final InventoryReservationRepository reservationRepository;

    public InventoryService(
            ProductRepository productRepository,
            InventoryReservationRepository reservationRepository
    ) {
        this.productRepository = productRepository;
        this.reservationRepository = reservationRepository;
    }

    public Product addProduct(String name, Integer quantity) {
        if (quantity == null || quantity < 0) {
            throw new IllegalArgumentException(
                    "Quantity cannot be negative"
            );
        }

        return productRepository.save(
                new Product(name, quantity)
        );
    }

    @Transactional
    public InventoryReservationResponse reserveStock(
            Long orderId,
            Long productId,
            Integer quantity
    ) {
        if (orderId == null || orderId <= 0
                || quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Valid order ID and positive quantity are required"
            );
        }

        // Lock product first. Requests reserving the same product
        // are serialized by this database row lock.
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ProductNotFoundException(
                        "Product not found"
                ));

        // Check whether this order already has a reservation.
        var existing = reservationRepository.findByOrderId(orderId);

        if (existing.isPresent()) {
            InventoryReservation reservation = existing.get();

            if (!reservation.getProductId().equals(productId)
                    || !reservation.getQuantity().equals(quantity)) {
                throw new ReservationConflictException(
                        "Order already has a reservation with different details"
                );
            }

            if (reservation.getStatus() == ReservationStatus.RELEASED) {
                throw new ReservationConflictException(
                        "This order's reservation has already been released"
                );
            }

            // Idempotent response: no second stock deduction.
            return InventoryReservationResponse.from(reservation);
        }

        if (product.getAvailableQuantity() < quantity) {
            throw new InsufficientStockException(
                    "Insufficient stock"
            );
        }

        product.setAvailableQuantity(
                product.getAvailableQuantity() - quantity
        );

        productRepository.save(product);

        InventoryReservation reservation =
                new InventoryReservation(
                        orderId,
                        productId,
                        quantity
                );

        InventoryReservation saved =
                reservationRepository.save(reservation);

        return InventoryReservationResponse.from(saved);
    }

    @Transactional
    public InventoryReservationResponse releaseStock(Long orderId) {

        // First find the reservation to discover which product to lock.
        InventoryReservation initial =
                reservationRepository.findByOrderId(orderId)
                        .orElseThrow(() -> new ReservationNotFoundException(
                                "Reservation not found for order " + orderId
                        ));

        // Always lock the product before locking the reservation.
        // This keeps the lock order consistent with reserveStock().
        Product product =
                productRepository.findByIdForUpdate(initial.getProductId())
                        .orElseThrow(() -> new ProductNotFoundException(
                                "Product not found"
                        ));

        InventoryReservation reservation =
                reservationRepository.findByOrderIdForUpdate(orderId)
                        .orElseThrow(() -> new ReservationNotFoundException(
                                "Reservation not found for order " + orderId
                        ));

        if (reservation.getStatus() == ReservationStatus.RELEASED) {
            // Already released. Do not add stock again.
            return InventoryReservationResponse.from(reservation);
        }

        product.setAvailableQuantity(
                product.getAvailableQuantity() + reservation.getQuantity()
        );

        productRepository.save(product);

        reservation.setStatus(ReservationStatus.RELEASED);

        InventoryReservation saved =
                reservationRepository.save(reservation);

        return InventoryReservationResponse.from(saved);
    }
}
