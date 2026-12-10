package com.legacytonew.bugzooky.parity.driver;

/**
 * Thrown when a driver can't perform a step yet. The runner reports the scenario as not covered
 * (⬜) for that driver, which lowers coverage but not the parity score.
 */
public final class NotCovered extends RuntimeException {

    public NotCovered(String what) {
        super(what);
    }
}
