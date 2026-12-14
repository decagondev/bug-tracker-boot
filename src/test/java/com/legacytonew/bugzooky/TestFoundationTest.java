package com.legacytonew.bugzooky;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;

/**
 * Proves the test foundation itself works against the running app: the client keeps the session and the
 * CSRF token as a browser does, and the helpers read the API. The full smoke suite is W1.S5.
 */
class TestFoundationTest extends BugzookyWebTest {

    @Test
    void anonymousVisitorIsRefusedByTheApiAndSentToTheAppsLoginByAPagesAddress() {
        assertThat(web.get("/api/v1/bugs").status()).isEqualTo(401);

        Page list = web.get("/bugs");
        assertThat(list.status()).isEqualTo(301);
        assertThat(list.location()).hasValueSatisfying(l -> assertThat(l).endsWith("/examples/app/bugs"));
    }

    @Test
    void theClientSendsTheCsrfTokenItsCookieHolds() {
        assertThat(web.apiToken()).isNotBlank();
        assertThat(web.jsonWithoutToken("POST", "/api/v1/auth/logout", "").status()).as("without the token").isEqualTo(403);
        assertThat(web.json("POST", "/api/v1/auth/logout", "").status()).as("with it").isEqualTo(204);
    }

    @Test
    void loginKeepsTheSessionAndShowsTheSeedBugs() {
        Page login = loginAs("scooby", "scooby");

        assertThat(login.status()).isEqualTo(200);
        assertThat(login.body()).contains("\"username\":\"scooby\"");
        assertThat(bugListRows()).extracting(row -> row.get(0)).containsExactly("0", "1", "2", "3", "4");
    }

    @Test
    void wrongPasswordLogsNoOneIn() {
        Page login = loginAs("scooby", "wrong");

        assertThat(login.status()).isEqualTo(401);
        assertThat(web.get("/api/v1/bugs").status()).as("still logged out").isEqualTo(401);
    }
}
