package com.legacytonew.bugzooky.parity.postgres;

import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.driver.rest.RestApiDriver;
import com.legacytonew.bugzooky.parity.driver.ParityDriver;

/** The REST driver against the app on PostgreSQL, which it can restart (W5.S6, BHV-046 and DEV-006). */
final class PostgresRestDriver implements DriverFactory {

    private final PostgresApp app;
    private final RestApiDriver rest;

    PostgresRestDriver(PostgresApp app) {
        this.app = app;
        this.rest = new RestApiDriver(app.contextRoot(), true);
    }

    @Override
    public String name() {
        return "rest-postgres";
    }

    @Override
    public String matrixColumn() {
        return "API";
    }

    @Override
    public boolean checksPresentation() {
        return rest.checksPresentation();
    }

    @Override
    public String description() {
        return "the REST API (/api/v1), the app on PostgreSQL at " + app.contextRoot();
    }

    @Override
    public ParityDriver open() {
        return rest.open();
    }

    @Override
    public void resetToSeed() {
        rest.resetToSeed();
    }

    @Override
    public void restart() {
        app.restart();
    }
}
