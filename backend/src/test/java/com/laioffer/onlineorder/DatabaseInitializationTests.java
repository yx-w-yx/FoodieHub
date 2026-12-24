package com.laioffer.onlineorder;

import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class DatabaseInitializationTests extends BaseIntegrationTest {

    // 1. Verify that Spring Boot connects to the test database
    @Test
    void shouldConnectToTestDatabase() {

        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals("foodiehub_test", databaseName);
    }

    // 2. Verify that all required tables exist
    @Test
    void shouldCreateAllRequiredTables() {

        List<String> tables = jdbcTemplate.queryForList(
                """
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'public'
                AND table_type = 'BASE TABLE'
                """,
                String.class
        );

        List<String> expectedTables = List.of(
                "customers",
                "authorities",
                "carts",
                "restaurants",
                "menu_items",
                "order_items",
                "orders",
                "order_details",
                "idempotency_keys"
        );

        assertTrue(tables.containsAll(expectedTables));
    }

    // 3. Verify initial restaurant data
    @Test
    void shouldInitializeRestaurants() {

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM restaurants",
                Integer.class
        );

        assertEquals(3, count);
    }

    // 4. Verify initial menu item data
    @Test
    void shouldInitializeMenuItems() {

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM menu_items",
                Integer.class
        );

        assertEquals(30, count);
    }

    // 5. Verify default inventory
    @Test
    void shouldInitializeStockToOneHundred() {

        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM menu_items
                WHERE stock = 100
                """,
                Integer.class
        );

        assertEquals(30, count);
    }

    // 6. Verify that no orders exist initially
    @Test
    void shouldStartWithEmptyOrders() {

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM orders",
                Integer.class
        );

        assertEquals(0, count);
    }

    // 7. Verify that no idempotency keys exist initially
    @Test
    void shouldStartWithEmptyIdempotencyKeys() {

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM idempotency_keys",
                Integer.class
        );

        assertEquals(0, count);
    }

    // 8. Verify that DevRunner does not create users
    @Test
    void shouldStartWithEmptyCustomers() {

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM customers",
                Integer.class
        );

        assertEquals(0, count);
    }
}