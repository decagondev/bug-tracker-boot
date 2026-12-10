package com.legacytonew.bugzooky.parity.driver;

/** Logging in and out, and reaching screens (which may send an anonymous user to login). */
public interface IdentityDriver extends ParityDriver {

    Outcome login(String username, String password);

    Outcome logout();

    /** Goes to a screen the way a user would (a link or a typed URL) and reports where they end up. */
    Outcome open(Screen screen);
}
