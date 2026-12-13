package com.legacytonew.bugzooky.parity.runner;

/** The result of one scenario against one driver. */
public enum Verdict {
    /** Behaves as the scenario says. */
    PASS,
    /** Behaves differently, or the run broke (the detail says which). */
    FAIL,
    /** The driver can't do a step yet: counts against coverage, not against the parity score. */
    NOT_COVERED,
    /**
     * Not run on this driver (W6.S10): the matrix marks the behaviour not applicable to its column, or a
     * deviation in that column replaces the scenario. Counts against nothing.
     */
    NOT_APPLICABLE
}
