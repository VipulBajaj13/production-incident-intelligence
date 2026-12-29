
package com.incidentintel.inventory;

import com.incidentintel.inventory.entity.Product;
import com.incidentintel.inventory.repository.ProductRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class InventoryConcurrencyTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ProductRepository productRepository;

    @Test
    void onlyOneRequestShouldReserveTheLastUnit() throws Exception {

        // Create a product with only one available unit.
        Product product = productRepository.save(
                new Product("Concurrency-" + UUID.randomUUID(), 1)
        );

        Long productId = product.getId();

        // Generate two distinct order IDs.
        // Each request represents a different order.
        long orderIdA = generateOrderId();
        long orderIdB = generateOrderId();

        HttpClient client = HttpClient.newHttpClient();

        HttpRequest requestA = HttpRequest.newBuilder()
                .uri(URI.create(
                        "http://localhost:" + port
                                + "/inventory/reserve?orderId=" + orderIdA
                                + "&productId=" + productId
                                + "&quantity=1"
                ))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        HttpRequest requestB = HttpRequest.newBuilder()
                .uri(URI.create(
                        "http://localhost:" + port
                                + "/inventory/reserve?orderId=" + orderIdB
                                + "&productId=" + productId
                                + "&quantity=1"
                ))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        // Synchronize both requests so they start together.
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {

            Future<HttpResponse<String>> futureA = executor.submit(() -> {
                ready.countDown();
                start.await();

                return client.send(
                        requestA,
                        HttpResponse.BodyHandlers.ofString()
                );
            });

            Future<HttpResponse<String>> futureB = executor.submit(() -> {
                ready.countDown();
                start.await();

                return client.send(
                        requestB,
                        HttpResponse.BodyHandlers.ofString()
                );
            });

            // Wait until both threads are ready.
            assertTrue(
                    ready.await(5, TimeUnit.SECONDS),
                    "Both requests should become ready"
            );

            // Release both requests together.
            start.countDown();

            HttpResponse<String> responseA =
                    futureA.get(15, TimeUnit.SECONDS);

            HttpResponse<String> responseB =
                    futureB.get(15, TimeUnit.SECONDS);

            List<Integer> statuses = List.of(
                    responseA.statusCode(),
                    responseB.statusCode()
            );

            System.out.println("Request A: "
                    + responseA.statusCode()
                    + " - " + responseA.body());

            System.out.println("Request B: "
                    + responseB.statusCode()
                    + " - " + responseB.body());

            // Exactly one reservation must succeed.
            assertEquals(
                    1,
                    statuses.stream().filter(s -> s == 200).count(),
                    "Exactly one request should succeed"
            );

            // The other request must receive insufficient stock.
            assertEquals(
                    1,
                    statuses.stream().filter(s -> s == 409).count(),
                    "Exactly one request should fail with 409"
            );

            // Verify the final database stock.
            Product updatedProduct =
                    productRepository.findById(productId).orElseThrow();

            assertEquals(
                    0,
                    updatedProduct.getAvailableQuantity(),
                    "Stock should be exactly zero"
            );

        } finally {
            executor.shutdownNow();
        }
    }

    private long generateOrderId() {
        return Long.parseLong(
                UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 15),
                16
        );
    }
}
