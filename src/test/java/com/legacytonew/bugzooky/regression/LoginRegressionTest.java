package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/**
 * Login and logout defects of the legacy pages, fixed when they moved to Spring MVC (W3.S11). Each test
 * failed on the Stripes pages first.
 */
@ExtendWith(OutputCaptureExtension.class)
class LoginRegressionTest extends BugzookyWebTest {

    private static final String NOBODY = "The Username 'nobody' does not exist. Please check your Username and try again.";

    @Test
    void BUG006_showingTheLoginPageLogsNoError(CapturedOutput output) {
        Page page = web.get("/bugzooky/Login.action");
        Page failed = loginAs("nobody", "x");

        assertThat(page.status()).isEqualTo(200);
        assertThat(failed.status()).isEqualTo(200);
        assertThat(output.getAll()).doesNotContain("Could not locate an ActionBean");
    }

    @Test
    void RISK005_aLoginLinkNamingAnUnknownUserShowsTheErrorInsteadOfFailing() {
        Page page = web.get("/bugzooky/Login.action?login=&username=nobody&password=x");

        assertThat(page.status()).as("the original failed with a 500").isEqualTo(200);
        // Since W4.S5 a link logs no one in (DEV-034): it shows the login page, the username filled in.
        assertThat(page.doc().select("ol > li").eachText()).doesNotContain(NOBODY);
        assertThat(page.doc().select("input[name=username]").attr("value")).isEqualTo("nobody");
    }

    @Test
    void RISK005_aLoginNamingBothEventsIsRefusedInsteadOfFailing() {
        Page page = web.get("/bugzooky/Login.action?login=&view=&username=scooby&password=scooby");

        assertThat(page.status()).as("the original failed with a 500").isEqualTo(400);
    }
}
