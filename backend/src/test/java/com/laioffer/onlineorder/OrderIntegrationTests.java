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

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class OrderIntegrationTests extends BaseIntegrationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private CartService cartService;

    private Long customerId;
    private Long cartId;
    private Long firstItemId;
    private Long secondItemId;
    private UUID idempotencyKey;

    // Prepare independent test data before each test
    @BeforeEach
    void setup() {

        // Verify that we are using the test database
        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals("foodiehub_test", databaseName);

        // Create a unique test customer
        customerId = jdbcTemplate.queryForObject(
                """
                INSERT INTO customers
                    (email, password, first_name, last_name)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """,
                Long.class,
                "test-" + UUID.randomUUID() + "@example.com",
                "test-password",
                "Test",
                "Customer"
        );

        // Create an empty shopping cart
        cartId = jdbcTemplate.queryForObject(
                """
                INSERT INTO carts (customer_id, total_price)
                VALUES (?, 0)
                RETURNING id
                """,
                Long.class,
                customerId
        );

        // Create independent menu items for this test
        firstItemId = createMenuItem("Test Burger", "10.50", 100);
        secondItemId = createMenuItem("Test Fries", "4.25", 100);

        // Generate a unique idempotency key
        idempotencyKey = UUID.randomUUID();
    }

    // 1. Verify successful order creation
    @Test
    void placeOrder_shouldCreateOrderSuccessfully() {

        // Arrange
        cartService.addMenuItemToCart(customerId, firstItemId);

        // Act
        OrderDto order = orderService.placeOrder(
                customerId, idempotencyKey
        );

        // Assert
        assertNotNull(order);
        assertNotNull(order.orderId());
        assertNotNull(order.createdAt());
        assertEquals("PLACED", order.status());

        assertEquals(1, getOrderCount());

        Long savedCustomerId = jdbcTemplate.queryForObject(
                "SELECT customer_id FROM orders WHERE id = ?",
                Long.class,
                order.orderId()
        );

        assertEquals(customerId, savedCustomerId);

        Long associatedOrderId = jdbcTemplate.queryForObject(
                """
                SELECT order_id
                FROM idempotency_keys
                WHERE customer_id = ?
                  AND idempotency_key = ?
                """,
                Long.class,
                customerId,
                idempotencyKey
        );

        assertEquals(order.orderId(), associatedOrderId);
    }

    // 2. Verify total price calculation
    @Test
    void placeOrder_shouldCalculateTotalPriceCorrectly() {

        // Arrange: 2 burgers and 1 fries
        cartService.addMenuItemToCart(customerId, firstItemId);
        cartService.addMenuItemToCart(customerId, firstItemId);
        cartService.addMenuItemToCart(customerId, secondItemId);

        // Act
        OrderDto order = orderService.placeOrder(
                customerId, idempotencyKey
        );

        // Assert: 10.50 * 2 + 4.25 = 25.25
        BigDecimal expectedPrice = new BigDecimal("25.25");

        assertEquals(0, expectedPrice.compareTo(order.totalPrice()));

        BigDecimal savedPrice = jdbcTemplate.queryForObject(
                "SELECT total_price FROM orders WHERE id = ?",
                BigDecimal.class,
                order.orderId()
        );

        assertEquals(0, expectedPrice.compareTo(savedPrice));
    }

    // 3. Verify order detail snapshots
    @Test
    void placeOrder_shouldSaveOrderDetailsCorrectly() {

        // Arrange
        cartService.addMenuItemToCart(customerId, firstItemId);
        cartService.addMenuItemToCart(customerId, firstItemId);
        cartService.addMenuItemToCart(customerId, secondItemId);

        // Act
        OrderDto order = orderService.placeOrder(
                customerId, idempotencyKey
        );

        // Assert
        Integer detailCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM order_details
                WHERE order_id = ?
                """,
                Integer.class,
                order.orderId()
        );

        assertEquals(2, detailCount);

        Integer burgerCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM order_details
                WHERE order_id = ?
                  AND menu_item_id = ?
                  AND item_name = 'Test Burger'
                  AND unit_price = 10.50
                  AND quantity = 2
                """,
                Integer.class,
                order.orderId(),
                firstItemId
        );

        assertEquals(1, burgerCount);

        Integer friesCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM order_details
                WHERE order_id = ?
                  AND menu_item_id = ?
                  AND item_name = 'Test Fries'
                  AND unit_price = 4.25
                  AND quantity = 1
                """,
                Integer.class,
                order.orderId(),
                secondItemId
        );

        assertEquals(1, friesCount);
    }

    // 4. Verify inventory deduction
    @Test
    void placeOrder_shouldDeductStockCorrectly() {

        // Arrange
        cartService.addMenuItemToCart(customerId, firstItemId);
        cartService.addMenuItemToCart(customerId, firstItemId);
        cartService.addMenuItemToCart(customerId, secondItemId);

        assertEquals(100, getStock(firstItemId));
        assertEquals(100, getStock(secondItemId));

        // Act
        orderService.placeOrder(customerId, idempotencyKey);

        // Assert
        assertEquals(98, getStock(firstItemId));
        assertEquals(99, getStock(secondItemId));
    }

    // 5. Verify that checkout clears the shopping cart
    @Test
    void placeOrder_shouldClearCartAfterCheckout() {

        // Arrange
        cartService.addMenuItemToCart(customerId, firstItemId);
        cartService.addMenuItemToCart(customerId, secondItemId);

        assertEquals(2, getCartItemCount());

        // Act
        orderService.placeOrder(customerId, idempotencyKey);

        // Assert
        assertEquals(0, getCartItemCount());

        BigDecimal cartTotal = getCartTotal();

        assertEquals(0, BigDecimal.ZERO.compareTo(cartTotal));
    }

    // 6. Reject checkout with an empty cart
    @Test
    void placeOrder_whenCartIsEmpty_shouldReturnBadRequest() {

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.placeOrder(
                        customerId, idempotencyKey
                )
        );

        // Assert
        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertEquals(0, getOrderCount());
        assertEquals(0, getIdempotencyKeyCount());
    }

    // 7. Reject checkout when inventory is insufficient
    @Test
    void placeOrder_whenStockIsInsufficient_shouldReturnConflict() {

        // Arrange
        cartService.addMenuItemToCart(customerId, firstItemId);

        updateStock(firstItemId, 0);

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.placeOrder(
                        customerId, idempotencyKey
                )
        );

        // Assert
        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        assertEquals(0, getStock(firstItemId));
        assertEquals(0, getOrderCount());
        assertEquals(0, getIdempotencyKeyCount());
        assertEquals(1, getCartItemCount());

        assertEquals(
                0,
                new BigDecimal("10.50").compareTo(getCartTotal())
        );
    }

    // 8. Verify transaction rollback across multiple items
    @Test
    void placeOrder_whenSecondItemIsOutOfStock_shouldRollbackStockDeduction() {

        // Arrange
        cartService.addMenuItemToCart(customerId, firstItemId);
        cartService.addMenuItemToCart(customerId, secondItemId);

        // The service deducts stock in ascending menu item ID order
        assertTrue(firstItemId < secondItemId);

        updateStock(firstItemId, 100);
        updateStock(secondItemId, 0);

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.placeOrder(
                        customerId, idempotencyKey
                )
        );

        // Assert
        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        // The first item's stock must be restored
        assertEquals(100, getStock(firstItemId));

        // The second item's stock must remain unchanged
        assertEquals(0, getStock(secondItemId));

        // No order or idempotency record should remain
        assertEquals(0, getOrderCount());
        assertEquals(0, getIdempotencyKeyCount());

        // The original cart must remain intact
        assertEquals(2, getCartItemCount());

        assertEquals(
                0,
                new BigDecimal("14.75").compareTo(getCartTotal())
        );
    }

    // 9. Verify idempotent checkout
    @Test
    void placeOrder_withSameIdempotencyKey_shouldReturnExistingOrder() {

        // Arrange
        cartService.addMenuItemToCart(customerId, firstItemId);

        // Act: first checkout
        OrderDto firstOrder = orderService.placeOrder(
                customerId, idempotencyKey
        );

        // Act: retry using the same idempotency key
        OrderDto secondOrder = orderService.placeOrder(
                customerId, idempotencyKey
        );

        // Assert: both requests return the same order
        assertEquals(firstOrder.orderId(), secondOrder.orderId());

        assertEquals(
                0,
                firstOrder.totalPrice()
                        .compareTo(secondOrder.totalPrice())
        );

        // Only one order should exist
        assertEquals(1, getOrderCount());

        // Inventory should be deducted only once
        assertEquals(99, getStock(firstItemId));

        // Only one idempotency record should exist
        assertEquals(1, getIdempotencyKeyCount());

        assertEquals(0, getCartItemCount());
    }

    // 10. Retry a failed checkout using the same key
    @Test
    void placeOrder_afterFailedCheckout_shouldAllowRetryWithSameKey() {

        // Arrange
        cartService.addMenuItemToCart(customerId, firstItemId);

        updateStock(firstItemId, 0);

        // Act: first checkout fails
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.placeOrder(
                        customerId, idempotencyKey
                )
        );

        // Verify rollback
        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        assertEquals(0, getOrderCount());
        assertEquals(0, getIdempotencyKeyCount());
        assertEquals(1, getCartItemCount());

        // Restore inventory
        updateStock(firstItemId, 100);

        // Retry using the original idempotency key
        OrderDto order = orderService.placeOrder(
                customerId, idempotencyKey
        );

        // Assert
        assertNotNull(order.orderId());
        assertEquals("PLACED", order.status());
        assertEquals(1, getOrderCount());
        assertEquals(1, getIdempotencyKeyCount());
        assertEquals(99, getStock(firstItemId));
        assertEquals(0, getCartItemCount());
    }

    // ---------------- Helper Methods ----------------

    // Create an independent menu item
    private Long createMenuItem(
            String name,
            String price,
            int stock
    ) {

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO menu_items
                    (restaurant_id, name, price, stock)
                VALUES (
                    (SELECT MIN(id) FROM restaurants),
                    ?, ?, ?
                )
                RETURNING id
                """,
                Long.class,
                name,
                new BigDecimal(price),
                stock
        );
    }

    // Retrieve current inventory
    private int getStock(Long menuItemId) {

        return jdbcTemplate.queryForObject(
                "SELECT stock FROM menu_items WHERE id = ?",
                Integer.class,
                menuItemId
        );
    }

    // Update inventory for a test scenario
    private void updateStock(Long menuItemId, int stock) {

        int updatedRows = jdbcTemplate.update(
                "UPDATE menu_items SET stock = ? WHERE id = ?",
                stock,
                menuItemId
        );

        assertEquals(1, updatedRows);
    }

    // Count orders belonging to the current test customer
    private int getOrderCount() {

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM orders
                WHERE customer_id = ?
                """,
                Integer.class,
                customerId
        );
    }

    // Count items in the current shopping cart
    private int getCartItemCount() {

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM order_items
                WHERE cart_id = ?
                """,
                Integer.class,
                cartId
        );
    }

    // Retrieve the current shopping cart total
    private BigDecimal getCartTotal() {

        return jdbcTemplate.queryForObject(
                """
                SELECT total_price
                FROM carts
                WHERE id = ?
                """,
                BigDecimal.class,
                cartId
        );
    }

    // Count idempotency records for the current customer
    private int getIdempotencyKeyCount() {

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
}