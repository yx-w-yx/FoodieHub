package com.laioffer.onlineorder;

import com.laioffer.onlineorder.model.OrderDto;
import com.laioffer.onlineorder.service.CartService;
import com.laioffer.onlineorder.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class OrderConcurrencyTests extends BaseIntegrationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private CartService cartService;

    private static final int THREAD_COUNT = 10;

    private Long menuItemId;

    @BeforeEach
    void setup() {

        // Verify the test database
        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals("foodiehub_test", databaseName);

        // Create an independent menu item for each test
        menuItemId = jdbcTemplate.queryForObject(
                """
                INSERT INTO menu_items
                    (restaurant_id, name, price, stock)
                VALUES (
                    (SELECT MIN(id) FROM restaurants),
                    'Concurrency Test Burger',
                    10.00,
                    100
                )
                RETURNING id
                """,
                Long.class
        );
    }

    // 1. Prevent overselling when only one item remains
    @Test
    void concurrentCheckout_withOneStock_shouldAllowOnlyOneOrder()
            throws Exception {

        // Arrange
        updateStock(1);

        List<Callable<CheckoutResult>> tasks = new ArrayList<>();

        for (int i = 0; i < THREAD_COUNT; i++) {

            Long customerId = createCustomerWithCart();

            cartService.addMenuItemToCart(customerId, menuItemId);

            UUID key = UUID.randomUUID();

            tasks.add(() -> checkout(customerId, key));
        }

        // Act
        List<CheckoutResult> results = executeConcurrently(tasks);

        // Assert
        assertEquals(1, countSuccessfulOrders(results));

        assertEquals(
                9,
                countFailures(results, HttpStatus.CONFLICT)
        );

        assertEquals(0, getStock());
        assertEquals(1, getOrderCount());
        assertEquals(1, getPurchasedQuantity());

        // Failed customers should retain their cart items
        assertEquals(9, getRemainingCartItems());
    }

    // 2. Prevent overselling when five items remain
    @Test
    void concurrentCheckout_withFiveStock_shouldAllowFiveOrders()
            throws Exception {

        // Arrange
        updateStock(5);

        List<Callable<CheckoutResult>> tasks = new ArrayList<>();

        for (int i = 0; i < THREAD_COUNT; i++) {

            Long customerId = createCustomerWithCart();

            cartService.addMenuItemToCart(customerId, menuItemId);

            UUID key = UUID.randomUUID();

            tasks.add(() -> checkout(customerId, key));
        }

        // Act
        List<CheckoutResult> results = executeConcurrently(tasks);

        // Assert
        assertEquals(5, countSuccessfulOrders(results));

        assertEquals(
                5,
                countFailures(results, HttpStatus.CONFLICT)
        );

        assertEquals(0, getStock());
        assertEquals(5, getOrderCount());
        assertEquals(5, getPurchasedQuantity());
        assertEquals(5, getRemainingCartItems());
    }

    // 3. Verify concurrent requests with the same idempotency key
    @Test
    void concurrentCheckout_withSameKey_shouldCreateOnlyOneOrder()
            throws Exception {

        // Arrange
        Long customerId = createCustomerWithCart();

        cartService.addMenuItemToCart(customerId, menuItemId);

        UUID sharedKey = UUID.randomUUID();

        List<Callable<CheckoutResult>> tasks = new ArrayList<>();

        for (int i = 0; i < THREAD_COUNT; i++) {
            tasks.add(() -> checkout(customerId, sharedKey));
        }

        // Act
        List<CheckoutResult> results = executeConcurrently(tasks);

        // Assert: all requests should return successfully
        assertEquals(
                THREAD_COUNT,
                countSuccessfulOrders(results)
        );

        // All requests must return the same order ID
        Set<Long> orderIds = new HashSet<>();

        for (CheckoutResult result : results) {
            assertNotNull(result.orderId());
            orderIds.add(result.orderId());
        }

        assertEquals(1, orderIds.size());

        // Verify actual database state
        assertEquals(1, getOrderCount());
        assertEquals(1, getPurchasedQuantity());
        assertEquals(99, getStock());
        assertEquals(0, getRemainingCartItems());

        assertEquals(1, getIdempotencyKeyCount(customerId));

        Long associatedOrderId = jdbcTemplate.queryForObject(
                """
                SELECT order_id
                FROM idempotency_keys
                WHERE customer_id = ?
                  AND idempotency_key = ?
                """,
                Long.class,
                customerId,
                sharedKey
        );

        assertTrue(orderIds.contains(associatedOrderId));
    }

    // 4. Verify cart locking with different idempotency keys
    @Test
    void concurrentCheckout_withDifferentKeys_shouldCreateOnlyOneOrder()
            throws Exception {

        // Arrange
        Long customerId = createCustomerWithCart();

        cartService.addMenuItemToCart(customerId, menuItemId);

        List<Callable<CheckoutResult>> tasks = new ArrayList<>();

        for (int i = 0; i < THREAD_COUNT; i++) {

            // Each request uses a different key
            UUID key = UUID.randomUUID();

            tasks.add(() -> checkout(customerId, key));
        }

        // Act
        List<CheckoutResult> results = executeConcurrently(tasks);

        // Assert: only the first checkout should succeed
        assertEquals(1, countSuccessfulOrders(results));

        // Remaining requests should find an empty cart
        assertEquals(
                9,
                countFailures(results, HttpStatus.BAD_REQUEST)
        );

        assertEquals(1, getOrderCount());
        assertEquals(1, getPurchasedQuantity());
        assertEquals(99, getStock());
        assertEquals(0, getRemainingCartItems());

        // Failed transactions must not retain idempotency keys
        assertEquals(1, getIdempotencyKeyCount(customerId));
    }

    // ---------------- Concurrency Helpers ----------------

    // Execute all checkout tasks concurrently
    private List<CheckoutResult> executeConcurrently(
            List<Callable<CheckoutResult>> tasks
    ) throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(tasks.size());

        CyclicBarrier barrier = new CyclicBarrier(tasks.size());

        List<Future<CheckoutResult>> futures = new ArrayList<>();

        try {

            // Submit all tasks to the thread pool
            for (Callable<CheckoutResult> task : tasks) {

                Future<CheckoutResult> future = executor.submit(() -> {

                    // Wait until all threads are ready
                    barrier.await(15, TimeUnit.SECONDS);

                    // Start checkout
                    return task.call();
                });

                futures.add(future);
            }

            List<CheckoutResult> results = new ArrayList<>();

            // Collect results and propagate unexpected failures
            long deadline = System.nanoTime()
                    + TimeUnit.SECONDS.toNanos(60);

            for (Future<CheckoutResult> future : futures) {

                long remaining = deadline - System.nanoTime();

                results.add(
                        future.get(
                                Math.max(0, remaining),
                                TimeUnit.NANOSECONDS
                        )
                );
            }

            return results;

        } finally {

            // Shut down the thread pool
            executor.shutdownNow();

            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Checkout threads did not terminate"
                );
            }
        }
    }

    // Perform checkout and capture expected business exceptions
    private CheckoutResult checkout(
            Long customerId,
            UUID idempotencyKey
    ) {

        try {

            OrderDto order = orderService.placeOrder(
                    customerId,
                    idempotencyKey
            );

            return new CheckoutResult(
                    order.orderId(),
                    HttpStatus.OK.value()
            );

        } catch (ResponseStatusException exception) {

            return new CheckoutResult(
                    null,
                    exception.getStatusCode().value()
            );
        }
    }

    // Count successful checkout requests
    private long countSuccessfulOrders(
            List<CheckoutResult> results
    ) {

        return results.stream()
                .filter(result ->
                        result.statusCode() == HttpStatus.OK.value())
                .count();
    }

    // Count failed requests by status code
    private long countFailures(
            List<CheckoutResult> results,
            HttpStatus status
    ) {

        return results.stream()
                .filter(result ->
                        result.statusCode() == status.value())
                .count();
    }

    // ---------------- Database Helpers ----------------

    // Create an independent customer and shopping cart
    private Long createCustomerWithCart() {

        Long customerId = jdbcTemplate.queryForObject(
                """
                INSERT INTO customers
                    (email, password, first_name, last_name)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """,
                Long.class,
                "concurrent-" + UUID.randomUUID() + "@example.com",
                "test-password",
                "Test",
                "Customer"
        );

        jdbcTemplate.update(
                """
                INSERT INTO carts (customer_id, total_price)
                VALUES (?, 0)
                """,
                customerId
        );

        return customerId;
    }

    // Set inventory for the current test
    private void updateStock(int stock) {

        int updatedRows = jdbcTemplate.update(
                """
                UPDATE menu_items
                SET stock = ?
                WHERE id = ?
                """,
                stock,
                menuItemId
        );

        assertEquals(1, updatedRows);
    }

    // Retrieve current inventory
    private int getStock() {

        return jdbcTemplate.queryForObject(
                "SELECT stock FROM menu_items WHERE id = ?",
                Integer.class,
                menuItemId
        );
    }

    // Count distinct orders containing the test item
    private int getOrderCount() {

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(DISTINCT order_id)
                FROM order_details
                WHERE menu_item_id = ?
                """,
                Integer.class,
                menuItemId
        );
    }

    // Calculate total purchased quantity
    private int getPurchasedQuantity() {

        return jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(SUM(quantity), 0)
                FROM order_details
                WHERE menu_item_id = ?
                """,
                Integer.class,
                menuItemId
        );
    }

    // Count remaining shopping cart items
    private int getRemainingCartItems() {

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM order_items
                WHERE menu_item_id = ?
                """,
                Integer.class,
                menuItemId
        );
    }

    // Count idempotency records for a customer
    private int getIdempotencyKeyCount(Long customerId) {

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM idempotency_keys
                WHERE customer_id = ?
                """,
                Integer.class,
                customerId
        );
    }

    // Store the result of each checkout request
    private record CheckoutResult(
            Long orderId,
            int statusCode
    ) {
    }
}