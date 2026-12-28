
package com.incidentintel.inventory.controller;

import com.incidentintel.inventory.dto.InventoryReservationResponse;
import com.incidentintel.inventory.entity.Product;
import com.incidentintel.inventory.service.InventoryService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping("/reserve")
    public ResponseEntity<InventoryReservationResponse> reserveStock(
            @RequestParam Long productId,
            @RequestParam Integer quantity) {

        boolean reserved = inventoryService.reserveStock(
                productId, quantity
        );

        if (reserved) {
            return ResponseEntity.ok(
                    new InventoryReservationResponse(
                            true, "Stock reserved successfully"
                    )
            );
        }

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new InventoryReservationResponse(
                        false, "Insufficient stock"
                ));
    }

    @PostMapping("/products")
    public Product addProduct(
            @RequestParam String name,
            @RequestParam Integer quantity) {

        return inventoryService.addProduct(name, quantity);
    }

    @PostMapping("/release")
    public String releaseStock(
            @RequestParam Long productId,
            @RequestParam Integer quantity) {

        inventoryService.releaseStock(productId, quantity);

        return "Stock released successfully";
    }

}
