package com.legacytonew.bugzooky.parity.driver.html;

import java.net.URI;

import com.legacytonew.bugzooky.parity.driver.DriverContract;
import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/** The driver contract against the legacy pages this build serves. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles(TestResetController.PROFILE)
class LegacyHtmlDriverContractTest extends DriverContract {

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path}")
    private String contextPath;

    @Override
    protected DriverFactory factory() {
        return new LegacyHtmlDriver(URI.create("http://localhost:" + port + contextPath), true, Routes.CLEAN);
    }
}
