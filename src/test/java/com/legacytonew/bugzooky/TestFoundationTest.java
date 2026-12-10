package com.legacytonew.bugzooky;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;

/**
 * Proves the test foundation itself works against the real legacy app: the client keeps the session,
 * the form helper carries Stripes' hidden fields, and pages parse. The full smoke suite is W1.S5.
 */
class TestFoundationTest extends BugzookyWebTest {

    @Test
    void anonymousVisitorIsSentToLoginWithTheTargetPage() {
        Page list = web.get("/bugzooky/BugList.action");

        assertThat(list.status()).isEqualTo(302);
        assertThat(list.location()).hasValueSatisfying(l -> assertThat(l)
                .endsWith("/examples/bugzooky/Login.action?targetUrl=%2Fbugzooky%2FBugList.action"));
    }

    @Test
    void loginFormCarriesStripesHiddenFields() {
        var form = web.get("/bugzooky/Login.action").formFor("Login.action");

        assertThat(form.value("_sourcePage")).isNotBlank();
        assertThat(form.value("__fp")).isNotBlank();
    }

    @Test
    void loginKeepsTheSessionAndShowsTheSeedBugs() {
        Page login = loginAs("scooby", "scooby");

        assertThat(login.status()).isEqualTo(302);
        assertThat(login.location()).hasValueSatisfying(l -> assertThat(l).endsWith("/bugzooky/BugList.action"));
        assertThat(bugListRows()).extracting(row -> row.get(0)).containsExactly("0", "1", "2", "3", "4");
    }

    @Test
    void wrongPasswordStaysOnLoginPage() {
        Page login = loginAs("scooby", "wrong");

        // BHV-005: no redirect; the reason is shown since DEV-001 (smoke S03 and the parity scenarios check it).
        assertThat(login.status()).isEqualTo(200);
        assertThat(login.doc().select("form[action*=Login.action]")).hasSize(1);
        assertThat(web.get("/bugzooky/BugList.action").status()).as("still logged out").isEqualTo(302);
    }
}
