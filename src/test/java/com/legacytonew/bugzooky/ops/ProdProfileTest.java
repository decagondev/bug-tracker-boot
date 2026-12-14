package com.legacytonew.bugzooky.ops;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;

import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.PostgresContainer;
import com.legacytonew.bugzooky.support.WebClient;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The {@code prod} profile (W9.S6, US-04), as the container image runs the app: PostgreSQL, no seed and
 * no test hook, and the settings for running behind a proxy ({@code ProdLogsTest} reads its logs). The
 * container stands in for the production database. Skipped where Docker isn't running.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("prod")
@Import(PostgresContainer.class)
@Testcontainers(disabledWithoutDocker = true)
@DisabledIfSystemProperty(named = "bugzooky.storage", matches = ".+", disabledReason = "a run on a chosen store")
class ProdProfileTest {

    @LocalServerPort
    private int port;
    @Autowired
    private Environment settings;
    @Autowired
    private BugRepository bugs;

    private WebClient web() {
        return new WebClient(URI.create("http://localhost:" + port + "/examples"));
    }

    @Test
    void itStartsWithWhatTheDatabaseHoldsAndNoSeed() {
        assertThat(settings.getActiveProfiles()).as("prod brings the PostgreSQL settings with it").contains("prod", "postgres");
        assertThat(bugs.findAll()).isEmpty();
        assertThat(web().json("POST", "/api/v1/auth/login", "{\"username\": \"scooby\", \"password\": \"scooby\"}").status())
                .as("the seed's people don't exist here").isEqualTo(401);
    }

    @Test
    void theTestHookIsNotThere() {
        assertThat(web().post(TestResetController.PATH).status()).isEqualTo(404);
    }

    @Test
    void itIsReadyOnceItsDatabaseAnswers() {
        Page ready = web().get("/actuator/health/readiness");

        assertThat(ready.status()).isEqualTo(200);
        assertThat(ready.body()).contains("\"status\":\"UP\"").doesNotContain("PostgreSQL");
    }

    @Test
    void itIsSetUpToRunBehindAProxyThatEndsTls() {
        assertThat(settings.getProperty("server.forward-headers-strategy")).isEqualTo("native");
        assertThat(settings.getProperty("server.servlet.session.cookie.secure")).as("unless BUGZOOKY_SECURE_COOKIES says no").isEqualTo("true");
        assertThat(settings.getProperty("server.shutdown")).isEqualTo("graceful");
    }
}
