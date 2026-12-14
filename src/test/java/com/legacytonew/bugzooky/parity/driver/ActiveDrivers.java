package com.legacytonew.bugzooky.parity.driver;

import java.net.URI;
import java.util.List;

import com.legacytonew.bugzooky.parity.driver.html.LegacyHtmlDriver;

/**
 * The drivers {@code ParityTest} runs every scenario against: the legacy HTML driver (W1.S7), the REST driver
 * (W6.S10) and, when the build has it, the browser driver for the React app (W8.S9): its code is built with
 * {@code -Pspa}, and the app is in the build with {@code -Pfrontend}.
 */
public final class ActiveDrivers {

    static final String SPA_DRIVER = "com.legacytonew.bugzooky.parity.driver.spa.SpaDriver";

    private ActiveDrivers() {
    }

    /** @param contextRoot the app the build started, with the test-profile reset hook */
    public static List<DriverFactory> embedded(URI contextRoot) {
        List<DriverFactory> drivers = new java.util.ArrayList<>(List.of(
                new LegacyHtmlDriver(contextRoot, true, com.legacytonew.bugzooky.parity.driver.html.Routes.CLEAN),
                new com.legacytonew.bugzooky.parity.driver.rest.RestApiDriver(contextRoot, true)));
        spa(contextRoot).ifPresent(drivers::add);
        return List.copyOf(drivers);
    }

    /** The browser driver, if its code is built and the real app (not SpaHostingTest's stand-in) is served. */
    static java.util.Optional<DriverFactory> spa(URI contextRoot) {
        boolean theApp = ActiveDrivers.class.getResource("/static/app/index.html") != null
                && ActiveDrivers.class.getResource("/static/app/assets/app.js") == null;
        if (!theApp) {
            return java.util.Optional.empty();
        }
        try {
            return java.util.Optional.of((DriverFactory) Class.forName(SPA_DRIVER)
                    .getConstructor(URI.class, boolean.class).newInstance(contextRoot, true));
        } catch (ClassNotFoundException e) {
            return java.util.Optional.empty();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Couldn't make the browser driver", e);
        }
    }
}
