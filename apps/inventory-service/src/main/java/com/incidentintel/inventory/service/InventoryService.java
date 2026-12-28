
package com.incidentintel.inventory.service;

import com.incidentintel.inventory.entity.Product;
import com.incidentintel.inventory.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final ProductRepository productRepository;

    public InventoryService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional
    public boolean reserveStock(Long productId, Integer quantity) {

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        if (product.getAvailableQuantity() < quantity) {
            return false;
        }

        product.setAvailableQuantity(
                product.getAvailableQuantity() - quantity
        );

        productRepository.save(product);

        return true;
    }

    public Product addProduct(String name, Integer quantity) {

        Product product = new Product(name, quantity);

        return productRepository.save(product);
    }
}
