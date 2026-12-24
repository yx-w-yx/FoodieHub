package com.laioffer.onlineorder;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@ActiveProfiles("test")
@Import(BaseIntegrationTest.ContainerConfig.class)
public abstract class BaseIntegrationTest {

    // Provide direct access to the test database
    @Autowired
    protected JdbcTemplate jdbcTemplate;

    // Configure the PostgreSQL test container
    @TestConfiguration(proxyBeanMethods = false)
    static class ContainerConfig {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgresContainer() {

            return new PostgreSQLContainer("postgres:15-alpine")
                    .withDatabaseName("foodiehub_test")
                    .withUsername("test")
                    .withPassword("test")
                    .withInitScripts(
                            "database-init.sql",
                            "inventory-schema.sql",
                            "order-schema.sql",
                            "order-details-schema.sql",
                            "idempotency-schema.sql"
                    );
        }
    }
}