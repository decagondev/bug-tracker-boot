package com.legacytonew.bugzooky.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;

import com.legacytonew.bugzooky.support.LegacySourceViewerResources;
import com.legacytonew.bugzooky.support.WebClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;

/**
 * Guardrail GR-12: test-only endpoints must not exist outside the {@code test} profile. The app here
 * starts with its normal (default) profile, as in production.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(LegacySourceViewerResources.class)
class ResetHookProfileGuardTest {

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path}")
    private String contextPath;

    @Autowired
    private ApplicationContext context;

    @Test
    void resetControllerIsNotCreated() {
        assertThat(context.getEnvironment().getActiveProfiles()).doesNotContain(TestResetController.PROFILE);
        assertThat(context.getBeansOfType(TestResetController.class)).isEmpty();
    }

    @Test
    void resetUrlIsNotFound() {
        WebClient web = new WebClient(URI.create("http://localhost:" + port + contextPath));

        assertThat(web.post(TestResetController.PATH).status()).isEqualTo(404);
        assertThat(web.get(TestResetController.PATH).status()).isEqualTo(404);
    }

    @Test
    void notFoundResponsesArriveComplete() {
        WebClient web = new WebClient(URI.create("http://localhost:" + port + contextPath));

        // Regression test for BUG-016: the error body used to be cut off mid-transfer, which made the
        // request itself fail. Getting a parsed response back at all is the check.
        assertThat(web.get("/no-such-page").body()).contains("\"status\":404");
        assertThat(web.get("/bugzooky/NoSuch.action").status()).isEqualTo(404);
    }
}
