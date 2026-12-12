package com.legacytonew.bugzooky.web.mvc;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import org.junit.jupiter.api.Test;

/**
 * The server's language on every {@code .action} response, as Stripes' filter declared it (BHV-049): a
 * redirect, a refusal and an address that doesn't exist too, which render no page (W4.S2).
 */
class LegacyLanguageFilterTest extends BugzookyWebTest {

    @Test
    void responsesThatRenderNothingStillDeclareTheServersLanguage() {
        assertThat(web.get("/bugzooky/BugList.action").header("Content-Language")).as("redirect to login").contains("en-GB");
        assertThat(web.post("/bugzooky/SingleBug.action").header("Content-Language")).as("refused").contains("en-GB");
        assertThat(web.get("/bugzooky/Nope.action").header("Content-Language")).as("not found").contains("en-GB");
        assertThat(loginAs("scooby", "scooby").header("Content-Language")).as("login's redirect").contains("en-GB");
    }

    @Test
    void otherAddressesAreLeftAlone() {
        assertThat(web.get("/bugzooky/bugzooky.css").header("Content-Language")).isEmpty();
    }
}
