package com.legacytonew.bugzooky.ops;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * W9.S6 (US-04): a load balancer or an orchestrator can ask whether the app is up, without a login, and
 * learns nothing else: no details, and no other Actuator endpoint.
 */
class HealthTest extends BugzookyWebTest {

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness"})
    void anyoneCanAskWhetherTheAppIsUpAndIsToldOnlyThat(String address) {
        Page health = web.get(address);

        assertThat(health.status()).as(health.toString()).isEqualTo(200);
        assertThat(health.body().replaceAll("\\s", "")).as("the status, and nothing about the database or the disk")
                .contains("\"status\":\"UP\"").doesNotContain("components", "details", "database", "H2", "diskSpace");
    }

    @Test
    void theOverallAnswerNamesItsTwoProbesAndNothingMore() {
        assertThat(web.get("/actuator/health").body().replaceAll("\\s", ""))
                .isEqualTo("{\"groups\":[\"liveness\",\"readiness\"],\"status\":\"UP\"}");
    }

    @Test
    void someoneLoggedInIsToldNoMore() {
        loginAsScooby();

        assertThat(web.get("/actuator/health").body()).doesNotContain("components", "details");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator", "/actuator/env", "/actuator/beans", "/actuator/metrics", "/actuator/info",
            "/actuator/heapdump", "/actuator/loggers", "/actuator/shutdown", "/actuator/health/db"})
    void nothingElseOfActuatorAnswersLoggedInOrNot(String address) {
        assertThat(web.get(address).status()).as(address).isEqualTo(404);
        loginAsScooby();
        assertThat(web.get(address).status()).as(address + ", logged in").isEqualTo(404);
    }

    @Test
    void healthCanOnlyBeRead() {
        loginAsScooby();

        assertThat(web.json("POST", "/actuator/health", "{}").status()).isIn(404, 405);
        assertThat(web.json("POST", "/actuator/shutdown", "{}").status()).isEqualTo(404);
    }
}
