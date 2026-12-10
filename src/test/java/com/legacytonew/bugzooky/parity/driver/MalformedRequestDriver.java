package com.legacytonew.bugzooky.parity.driver;

/**
 * Requests a real browser would never send, for robustness behaviours that only exist on the
 * HTML forms (BHV-015). API and SPA drivers don't implement this; the matrix marks them ➖.
 */
public interface MalformedRequestDriver extends ParityDriver {

    /** Submits the bug form without Stripes' {@code _sourcePage} field. */
    Outcome saveBugWithoutSourcePage(BugForm form);
}
