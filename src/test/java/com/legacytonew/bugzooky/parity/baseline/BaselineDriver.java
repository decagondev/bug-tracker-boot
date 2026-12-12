package com.legacytonew.bugzooky.parity.baseline;

import java.net.URI;

import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.driver.ParityDriver;
import com.legacytonew.bugzooky.parity.driver.html.LegacyHtmlDriver;

/**
 * The legacy HTML driver pointed at the original app. Resetting to the seed restarts it, since it has
 * no reset hook; that also makes it the one driver that can run the restart scenario (BHV-046).
 */
public final class BaselineDriver implements DriverFactory {

    private final URI contextRoot;
    private final LegacyHtmlDriver html;
    private final Runnable restart;

    public BaselineDriver(URI contextRoot) {
        this(contextRoot, BaselineApp::restart);
    }

    BaselineDriver(URI contextRoot, Runnable restart) {
        this.contextRoot = contextRoot;
        this.html = new LegacyHtmlDriver(contextRoot, false, com.legacytonew.bugzooky.parity.driver.html.Routes.ORIGINAL);
        this.restart = restart;
    }

    @Override
    public String name() {
        return "baseline";
    }

    @Override
    public String matrixColumn() {
        return "HTML";
    }

    @Override
    public String description() {
        return "legacy HTML forms over HTTP at " + contextRoot + " (baseline/wave-0, restarted to reset)";
    }

    @Override
    public ParityDriver open() {
        return html.open();
    }

    @Override
    public void resetToSeed() {
        restart.run();
    }

    @Override
    public void restart() {
        restart.run();
    }
}
