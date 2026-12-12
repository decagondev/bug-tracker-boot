package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;

/**
 * Registration defects of the legacy pages, fixed when they moved to Spring MVC (W3.S13). Each test
 * failed on the Stripes pages first.
 */
class RegistrationRegressionTest extends BugzookyWebTest {

    private static final String REGISTER = "/bugzooky/Register.action";

    private Page step1(String first, String last, String username) {
        return web.get(REGISTER).formFor("Register.action").set("user.firstName", first).set("user.lastName", last)
                .set("user.username", username).submit("gotoStep2");
    }

    @Test
    void BUG048_theSecondStepPrintsTheFirstNameAsText() {
        Page step2 = step1("<b>Al</b>", "Bie", "newbie");

        assertThat(step2.doc().select("form p").first().text()).isEqualTo("Welcome <b>Al</b>, please pick a password:");
        assertThat(step2.doc().select("form p b")).as("no markup from the name").isEmpty();
    }

    @Test
    void RISK005_aLinkToTheSecondStepIsRefusedInsteadOfFailing() {
        Page page = web.get(REGISTER + "?gotoStep2=&user.firstName=a&user.lastName=b&user.username=linked");

        assertThat(page.status()).as("the original failed with a 500").isEqualTo(400);
    }

    @Test
    void RISK005_aLinkThatRegistersIsRefusedInsteadOfFailing() {
        Page page = web.get(REGISTER + "?register=&user.firstName=a&user.lastName=b&user.username=linked"
                + "&user.password=secret1&confirmPassword=secret1"); // secrets:allow (test password)

        assertThat(page.status()).as("the original failed with a 500").isEqualTo(400);
        assertThat(loginAs("linked", "secret1").status()).as("nobody was registered").isEqualTo(200);
    }

    @Test
    void RISK005_aRegistrationNamingBothButtonsIsRefusedInsteadOfFailing() {
        Page page = web.get(REGISTER).formFor("Register.action").set("user.firstName", "a").set("user.lastName", "b")
                .set("user.username", "bothbuttons").add("register", "Create Account").submit("gotoStep2");

        assertThat(page.status()).as("the original failed with a 500").isEqualTo(400);
    }

    @Test
    void RISK005_aRegistrationPostNotFromAPageIsRefusedInsteadOfFailing() {
        Page page = web.get(REGISTER).formFor("Register.action").set("user.firstName", "a").set("user.lastName", "b")
                .set("user.username", "notapage").remove("_sourcePage").remove("__fp").submit("gotoStep2");

        assertThat(page.status()).as("the original failed with a 500").isEqualTo(400);
    }
}
