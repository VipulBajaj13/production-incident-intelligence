
package com.incidentintel.inventory.controller;

import com.incidentintel.inventory.entity.Product;
import com.incidentintel.inventory.service.InventoryService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping("/reserve")
    public String reserveStock(
            @RequestParam Long productId,
            @RequestParam Integer quantity) {

        boolean reserved = inventoryService.reserveStock(
                productId, quantity
        );

        if (reserved) {
            return "Stock reserved successfully";
        }

        return "Insufficient stock";
    }

    @PostMapping("/products")
    public Product addProduct(
            @RequestParam String name,
            @RequestParam Integer quantity) {

        return inventoryService.addProduct(name, quantity);
    }
}
