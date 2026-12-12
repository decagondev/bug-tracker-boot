package com.legacytonew.bugzooky.parity.postgres;

import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.driver.ParityDriver;
import com.legacytonew.bugzooky.parity.driver.html.LegacyHtmlDriver;
import com.legacytonew.bugzooky.parity.driver.html.Routes;

/** The HTML driver against the app on PostgreSQL, which it can restart (W5.S6, BHV-046 and DEV-006). */
final class PostgresHtmlDriver implements DriverFactory {

    private final PostgresApp app;
    private final LegacyHtmlDriver html;

    PostgresHtmlDriver(PostgresApp app) {
        this.app = app;
        this.html = new LegacyHtmlDriver(app.contextRoot(), true, Routes.CLEAN);
    }

    @Override
    public String name() {
        return "html-postgres";
    }

    @Override
    public String matrixColumn() {
        return "HTML";
    }

    @Override
    public String description() {
        return "legacy HTML forms over HTTP, the app on PostgreSQL at " + app.contextRoot();
    }

    @Override
    public ParityDriver open() {
        return html.open();
    }

    @Override
    public void resetToSeed() {
        html.resetToSeed();
    }

    @Override
    public void restart() {
        app.restart();
    }
}
