package com.legacytonew.bugzooky.parity.driver;

import java.net.URI;
import java.util.List;

import com.legacytonew.bugzooky.parity.driver.html.LegacyHtmlDriver;

/**
 * The drivers {@code ParityTest} runs every scenario against: the legacy HTML driver now (W1.S7);
 * the REST driver joins in Wave 6 and the browser driver in Wave 8.
 */
public final class ActiveDrivers {

    private ActiveDrivers() {
    }

    /** @param contextRoot the app the build started, with the test-profile reset hook */
    public static List<DriverFactory> embedded(URI contextRoot) {
        return List.of(new LegacyHtmlDriver(contextRoot, true, com.legacytonew.bugzooky.parity.driver.html.Routes.CLEAN));
    }
}
