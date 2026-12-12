package com.legacytonew.bugzooky.parity.driver.html;

import java.net.URI;

import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.driver.NotCovered;
import com.legacytonew.bugzooky.parity.driver.ParityDriver;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.WebClient;
import com.legacytonew.bugzooky.testsupport.TestResetController;

/**
 * Drives the legacy HTML pages the way a browser does: real forms, Stripes' hidden fields, cookies.
 * The same URLs and field names are what the Thymeleaf pages must keep in Waves 3–5, so this driver
 * keeps working through the strangler migration.
 */
public final class LegacyHtmlDriver implements DriverFactory {

    private final URI contextRoot;
    private final boolean canReset;

    /**
     * @param contextRoot e.g. {@code http://localhost:8080/examples}
     * @param canReset whether the target has the test-profile reset hook ({@code POST /__test/reset})
     * @param routes where the target keeps its pages (W4.S7)
     */
    public LegacyHtmlDriver(URI contextRoot, boolean canReset, Routes routes) {
        this.contextRoot = contextRoot;
        this.canReset = canReset;
        this.routes = routes;
    }

    private final Routes routes;

    @Override
    public String name() {
        return "html";
    }

    @Override
    public String matrixColumn() {
        return "HTML";
    }

    @Override
    public String description() {
        return "legacy HTML forms over HTTP at " + contextRoot;
    }

    @Override
    public ParityDriver open() {
        return new LegacyHtmlSession(new WebClient(contextRoot).refusingMovedAddresses(), routes);
    }

    @Override
    public void resetToSeed() {
        if (!canReset) {
            throw new NotCovered("no reset hook at " + contextRoot);
        }
        Page reset = new WebClient(contextRoot).post(TestResetController.PATH);
        if (reset.status() != 204) {
            throw new IllegalStateException("Reset failed: " + reset);
        }
    }
}
