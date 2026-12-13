package com.legacytonew.bugzooky.parity.driver;

import java.net.URI;
import java.util.List;

import com.legacytonew.bugzooky.parity.driver.html.LegacyHtmlDriver;

/**
 * The drivers {@code ParityTest} runs every scenario against: the legacy HTML driver (W1.S7) and the
 * REST driver (W6.S10); the browser driver joins in Wave 8.
 */
public final class ActiveDrivers {

    private ActiveDrivers() {
    }

    /** @param contextRoot the app the build started, with the test-profile reset hook */
    public static List<DriverFactory> embedded(URI contextRoot) {
        return List.of(new LegacyHtmlDriver(contextRoot, true, com.legacytonew.bugzooky.parity.driver.html.Routes.CLEAN),
                new com.legacytonew.bugzooky.parity.driver.rest.RestApiDriver(contextRoot, true));
    }
}
