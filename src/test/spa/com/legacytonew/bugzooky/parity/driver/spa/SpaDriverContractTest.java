package com.legacytonew.bugzooky.parity.driver.spa;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.legacytonew.bugzooky.parity.driver.DriverContract;
import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import java.net.URI;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/** The driver contract against the React app this build serves, in Chrome (W8.S9). Needs -Pfrontend too. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles(TestResetController.PROFILE)
class SpaDriverContractTest extends DriverContract {

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path}")
    private String contextPath;

    @BeforeAll
    static void theAppIsInTheBuild() {
        assumeTrue(SpaDriverContractTest.class.getResource("/static/app/index.html") != null,
                "the React app isn't in this build: run with -Pfrontend");
    }

    @Override
    protected DriverFactory factory() {
        return new SpaDriver(URI.create("http://localhost:" + port + contextPath), true);
    }
}
