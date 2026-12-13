package com.legacytonew.bugzooky.parity.driver.rest;

import com.legacytonew.bugzooky.parity.driver.DriverContract;
import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/** The driver contract against the REST API this build serves (W6.S10). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles(TestResetController.PROFILE)
class RestApiDriverContractTest extends DriverContract {

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path}")
    private String contextPath;

    @Override
    protected DriverFactory factory() {
        return new RestApiDriver(URI.create("http://localhost:" + port + contextPath), true);
    }
}
