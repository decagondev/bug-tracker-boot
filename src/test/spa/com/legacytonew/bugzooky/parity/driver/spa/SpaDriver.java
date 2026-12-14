package com.legacytonew.bugzooky.parity.driver.spa;

import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.driver.NotCovered;
import com.legacytonew.bugzooky.parity.driver.ParityDriver;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.WebClient;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;
import java.net.URI;
import java.util.Map;

/**
 * Drives the React app in a real browser (W8.S9, US-26): Playwright for Java runs the installed Chrome
 * ({@code PW_CHANNEL}, default {@code chrome}; Playwright downloads no browser) against the app the target
 * serves at {@code /app/}. Each session is a fresh browser context, so its own cookies. The scenarios run
 * against it as against the pages: the app shows the pages' words, so its wording is compared too.
 *
 * <p>It is in {@code src/test/spa}, built only with {@code -Pspa}; {@code ActiveDrivers} adds it when it is
 * there and the build has the app ({@code -Pfrontend}).
 */
public final class SpaDriver implements DriverFactory {

    private static Playwright playwright;
    private static Browser browser;

    private final URI contextRoot;
    private final boolean canReset;

    /**
     * @param contextRoot e.g. {@code http://localhost:8080/examples}
     * @param canReset whether the target has the test-profile reset hook
     */
    public SpaDriver(URI contextRoot, boolean canReset) {
        this.contextRoot = contextRoot;
        this.canReset = canReset;
    }

    @Override
    public String name() {
        return "spa";
    }

    @Override
    public String matrixColumn() {
        return "SPA";
    }

    @Override
    public String description() {
        return "the React app in " + channel() + " at " + contextRoot + "/app/";
    }

    @Override
    public ParityDriver open() {
        return new SpaSession(browser(), contextRoot);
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

    private static String channel() {
        String channel = System.getenv("PW_CHANNEL");
        return channel == null || channel.isBlank() ? "chrome" : channel;
    }

    /** One browser for the whole run, closed when the JVM stops; each session gets its own context. */
    private static synchronized Browser browser() {
        if (browser == null) {
            playwright = Playwright.create(new Playwright.CreateOptions()
                    .setEnv(Map.of("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD", "1")));
            browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setChannel(channel()).setHeadless(true));
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                browser.close();
                playwright.close();
            }));
        }
        return browser;
    }
}
