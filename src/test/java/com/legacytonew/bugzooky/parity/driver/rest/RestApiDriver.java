package com.legacytonew.bugzooky.parity.driver.rest;

import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.driver.NotCovered;
import com.legacytonew.bugzooky.parity.driver.ParityDriver;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.WebClient;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import java.net.URI;

/**
 * Drives the REST API the way the React SPA will (W6.S10, ADR-017): JSON over the session the pages use,
 * the CSRF token from its cookie, and the outcome reported as the screen the SPA would show next. So the
 * same scenarios run against the pages and the API, and the scorecard's {@code rest} column says how much of
 * the legacy behaviour the API carries. Wording is the API's own: the scenarios check it on the pages, and
 * the API's golden files pin the API's ({@code ApiGoldenTest}).
 */
public final class RestApiDriver implements DriverFactory {

    private final URI contextRoot;
    private final boolean canReset;

    /**
     * @param contextRoot e.g. {@code http://localhost:8080/examples}
     * @param canReset whether the target has the test-profile reset hook
     */
    public RestApiDriver(URI contextRoot, boolean canReset) {
        this.contextRoot = contextRoot;
        this.canReset = canReset;
    }

    @Override
    public String name() {
        return "rest";
    }

    @Override
    public String matrixColumn() {
        return "API";
    }

    /** The API words its own refusals, pinned by its golden files; the scenarios check its behaviour (ADR-017). */
    @Override
    public boolean checksPresentation() {
        return false;
    }

    @Override
    public String description() {
        return "the REST API (/api/v1) as the SPA uses it, at " + contextRoot;
    }

    @Override
    public ParityDriver open() {
        return new RestApiSession(new WebClient(contextRoot).refusingMovedAddresses());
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
