package com.laioffer.onlineorder;

import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class PostgreSQLContainerTests {

    // Create an isolated PostgreSQL container
    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:15-alpine")
                    .withDatabaseName("foodiehub_test")
                    .withUsername("test")
                    .withPassword("test");

    // 1. Verify that the container starts successfully
    @Test
    void containerShouldBeRunning() {

        assertTrue(postgres.isRunning());

        System.out.println("PostgreSQL container started successfully");
        System.out.println("Database URL: " + postgres.getJdbcUrl());
    }

    // 2. Verify database connectivity
    @Test
    void shouldConnectToTestDatabase() throws Exception {

        try (Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
        )) {

            assertNotNull(connection);
            assertTrue(connection.isValid(5));

            System.out.println("Database connection successful");
        }
    }

    // 3. Verify that SQL queries work correctly
    @Test
    void shouldExecuteSqlQuery() throws Exception {

        try (
                Connection connection = DriverManager.getConnection(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword()
                );

                Statement statement = connection.createStatement();

                ResultSet resultSet = statement.executeQuery(
                        "SELECT current_database()"
                )
        ) {

            assertTrue(resultSet.next());

            String databaseName = resultSet.getString(1);

            assertEquals("foodiehub_test", databaseName);

            System.out.println("Connected database: " + databaseName);
        }
    }
}