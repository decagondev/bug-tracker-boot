package com.legacytonew.bugzooky.parity.driver;

import java.util.List;

/**
 * The drivers {@code ParityTest} runs every scenario against. Empty until the first real driver
 * (the legacy HTML driver, W1.S7); the REST driver joins in Wave 6 and the browser driver in Wave 8.
 */
public final class ActiveDrivers {

    private ActiveDrivers() {
    }

    public static List<DriverFactory> all() {
        return List.of();
    }
}
