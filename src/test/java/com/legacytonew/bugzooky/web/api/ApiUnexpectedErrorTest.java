package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** W6.S3: an API controller that fails unexpectedly answers a 500 problem, not Spring Boot's error JSON. */
@Import(ApiUnexpectedErrorTest.Failing.class)
class ApiUnexpectedErrorTest extends BugzookyWebTest {

    static final String PATH = ApiPaths.BASE + "/__failing";

    /** Only in this test's context: a nested class of a test isn't picked up by the app's scan. */
    @RestController
    static class Failing {

        @GetMapping(PATH)
        String fail() {
            throw new IllegalStateException("the secret cause");
        }
    }

    @Test
    void theFailureIsA500ProblemThatKeepsItsCauseToItself() {
        loginAsScooby();

        Page failed = web.get(PATH);

        assertThat(failed.status()).isEqualTo(500);
        assertThat(failed.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        assertThat(failed.body()).contains("Something went wrong on the server.").doesNotContain("secret")
                .doesNotContain("timestamp");
    }
}
