package com.legacytonew.bugzooky.web.spa;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;

/**
 * W7.S2 (ADR-004): the jar serves the React app's build at {@code /examples/app/}, on the same origin as the
 * API, so its session cookie and CSRF token work without CORS. Anyone may load it: it asks the API who is
 * signed in. The files here are a test fixture in {@code src/test/resources/static/app/}; {@code -Pfrontend}
 * puts the real build in the same place in the jar.
 */
class SpaHostingTest extends BugzookyWebTest {

    /** -Pspa serves the real app instead of the stand-in, so the stand-in's own words aren't there to check. */
    @org.junit.jupiter.api.BeforeEach
    void theStandInIsServed() {
        org.junit.jupiter.api.Assumptions.assumeTrue(getClass().getResource("/static/app/assets/app.js") != null,
                "the real app is served (-Pspa), not the stand-in");
    }

    @Test
    void theAppsPageIsServedToAnyoneAtItsFolder() {
        Page page = web.get("/app/");

        assertThat(page.status()).as(page.body()).isEqualTo(200);
        assertThat(page.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("text/html"));
        assertThat(page.body()).contains("<div id=\"root\"></div>").contains("test fixture");
    }

    @Test
    void theFolderWithoutItsSlashIsSentToIt() {
        Page page = web.get("/app");

        assertThat(page.status()).isIn(301, 302);
        assertThat(page.location()).hasValue("/examples/app/");
    }

    @Test
    void itsScriptsAreServedToAnyone() {
        Page script = web.get("/app/assets/app.js");

        assertThat(script.status()).isEqualTo(200);
        assertThat(script.body()).contains("fixture");
        assertThat(web.get("/app/index.html").status()).isEqualTo(200);
    }

    @Test
    void aFileTheBuildDoesNotHaveIsNotFound() {
        assertThat(web.get("/app/assets/missing.js").status()).isEqualTo(404);
    }
}
