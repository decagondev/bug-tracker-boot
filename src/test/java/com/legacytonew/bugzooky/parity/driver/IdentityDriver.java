package com.legacytonew.bugzooky.parity.driver;

/** Logging in and out, registering, and reaching screens (which may send an anonymous user to login). */
public interface IdentityDriver extends ParityDriver {

    /**
     * Logs in like a user: on the login screen the session is already on (after being sent there
     * from a protected page, so the original destination is kept), otherwise on a freshly opened one.
     */
    Outcome login(String username, String password);

    Outcome logout();

    /** Goes to a screen the way a user would (a link or a typed URL) and reports where they end up. */
    Outcome open(Screen screen);

    /**
     * Creates an account through the registration screens. Stops where the user would be stopped
     * (e.g. step one rejected) and reports that outcome.
     */
    Outcome register(Registration registration);
}
