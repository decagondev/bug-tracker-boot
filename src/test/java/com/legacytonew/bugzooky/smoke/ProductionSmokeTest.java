package com.legacytonew.bugzooky.smoke;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.util.Map;

import com.legacytonew.bugzooky.support.PostgresContainer;
import com.legacytonew.bugzooky.support.WebClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The smoke checks as the schedule runs them against production (W9.S7, US-24): read-only, logged in
 * as a monitoring account and not a seed user, on a database that may hold no bugs yet. The app runs
 * its {@code prod} profile on PostgreSQL in a container. No check may fail there: one that needs data
 * production may not have is skipped. Skipped where Docker isn't running.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "BUGZOOKY_SECURE_COOKIES=false")
@ActiveProfiles("prod")
@Import(PostgresContainer.class)
@Testcontainers(disabledWithoutDocker = true)
@DisabledIfSystemProperty(named = "bugzooky.storage", matches = ".+", disabledReason = "a run on a chosen store")
class ProductionSmokeTest extends SmokeChecks {

    private static final SmokeAccount MONITOR = new SmokeAccount("monitor", "monitor-pass-1");
    private static boolean registered;

    @LocalServerPort
    private int port;
    @Value("${server.servlet.context-path}")
    private String contextPath;

    @Override
    protected URI target() {
        return URI.create("http://localhost:" + port + contextPath);
    }

    @Override
    protected boolean writesAllowed() {
        return false;
    }

    @Override
    protected SmokeAccount account() {
        return MONITOR;
    }

    @BeforeEach
    void theMonitoringAccountExists() {
        if (!registered) {
            int status = new WebClient(target()).json("POST", "/api/v1/auth/register", "{\"username\": \"monitor\", "
                    + "\"firstName\": \"Smoke\", \"lastName\": \"Monitor\", \"password\": \"monitor-pass-1\", "
                    + "\"confirmPassword\": \"monitor-pass-1\"}").status();
            assertThat(status).as("registering the monitoring account").isEqualTo(201);
            registered = true;
        }
    }

    @Test
    void aRunThatMayWriteExpectsASeededInstanceAndFailsOnThisEmptyOne() {
        SmokeChecks readWrite = new SmokeChecks() {
            @Override
            protected URI target() {
                return ProductionSmokeTest.this.target();
            }

            @Override
            protected boolean writesAllowed() {
                return true;
            }

            @Override
            protected SmokeAccount account() {
                return MONITOR;
            }
        };
        readWrite.freshSession();

        assertThatThrownBy(readWrite::s04LoginListsTheBugs).isInstanceOf(AssertionError.class).hasMessageContaining("bugs listed");
    }

    @Test
    void theAccountComesFromTheEnvironmentAndIsTheSeedUserWithoutOne() {
        assertThat(SmokeAccount.from(Map.of("SMOKE_USERNAME", "monitor", "SMOKE_PASSWORD", "secret")))
                .isEqualTo(new SmokeAccount("monitor", "secret"));
        assertThat(SmokeAccount.from(Map.of())).as("a local or throwaway instance").isEqualTo(new SmokeAccount("scooby", "scooby"));
        assertThat(SmokeAccount.from(Map.of("SMOKE_USERNAME", "", "SMOKE_PASSWORD", " ")))
                .as("CI passes unset secrets as empty").isEqualTo(new SmokeAccount("scooby", "scooby"));
        assertThat(SmokeAccount.from(Map.of("SMOKE_USERNAME", "monitor", "SMOKE_PASSWORD", "")))
                .as("half an account is none").isEqualTo(new SmokeAccount("scooby", "scooby"));
        assertThat(new SmokeAccount("monitor", "secret").toString()).as("a failure message can't show it").doesNotContain("secret");
    }
}
