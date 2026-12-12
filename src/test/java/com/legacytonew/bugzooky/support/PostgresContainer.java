package com.legacytonew.bugzooky.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL in a container for the tests that {@code @Import} it (W5.S4): the same image as
 * {@code compose.yaml}, wired in as the data source. Tests sharing one context share one container.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresContainer {

    /** The image {@code compose.yaml} runs. */
    public static final String IMAGE = "postgres:18";

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer(IMAGE);
    }
}
