package com.legacytonew.bugzooky.parity.scenario;

import com.legacytonew.bugzooky.parity.driver.AdminDriver;
import com.legacytonew.bugzooky.parity.driver.ApiDetailsDriver;
import com.legacytonew.bugzooky.parity.driver.AttachmentDriver;
import com.legacytonew.bugzooky.parity.driver.BugDriver;
import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.driver.IdentityDriver;
import com.legacytonew.bugzooky.parity.driver.HtmlDetailsDriver;
import com.legacytonew.bugzooky.parity.driver.LayoutDriver;
import com.legacytonew.bugzooky.parity.driver.NotCovered;
import com.legacytonew.bugzooky.parity.driver.ParityDriver;
import com.legacytonew.bugzooky.parity.oracle.GoldenSeed;

/**
 * What a scenario's steps can use: the capability ports of one driver session, the reset, and the
 * golden seed. Asking for a port the driver doesn't implement throws {@link NotCovered}.
 */
public final class ScenarioContext {

    private final DriverFactory factory;
    private final ParityDriver driver;

    public ScenarioContext(DriverFactory factory, ParityDriver driver) {
        this.factory = factory;
        this.driver = driver;
    }

    public IdentityDriver identity() { return port(IdentityDriver.class); }

    public BugDriver bugs() { return port(BugDriver.class); }

    public AttachmentDriver attachments() { return port(AttachmentDriver.class); }

    public AdminDriver admin() { return port(AdminDriver.class); }

    public HtmlDetailsDriver html() { return port(HtmlDetailsDriver.class); }

    public ApiDetailsDriver api() { return port(ApiDetailsDriver.class); }

    public LayoutDriver layout() { return port(LayoutDriver.class); }

    public void resetToSeed() { factory.resetToSeed(); }

    /** Restarts the application under test (NotCovered for most drivers). */
    public void restart() { factory.restart(); }

    public GoldenSeed seed() { return GoldenSeed.load(); }

    public String driverName() { return factory.name(); }

    /** Whether messages are compared word for word on this driver (ADR-017). */
    public boolean checksPresentation() { return factory.checksPresentation(); }

    private <P> P port(Class<P> type) {
        if (type.isInstance(driver)) {
            return type.cast(driver);
        }
        throw new NotCovered(factory.name() + " has no " + type.getSimpleName());
    }
}
