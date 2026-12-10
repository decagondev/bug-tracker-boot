package com.legacytonew.bugzooky.smoke;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;

import com.legacytonew.bugzooky.support.LegacySourceViewerResources;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** The smoke checks against the app this build starts, on seed data reset before every check. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles(TestResetController.PROFILE)
@Import(LegacySourceViewerResources.class)
class EmbeddedSmokeTest extends SmokeChecks {

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path}")
    private String contextPath;

    @Override
    protected URI target() {
        return URI.create("http://localhost:" + port + contextPath);
    }

    @Override
    protected boolean writesAllowed() {
        return true;
    }

    @BeforeEach
    void seedData() {
        assertThat(web.post(TestResetController.PATH).status()).as("reset hook").isEqualTo(204);
    }
}
