package com.legacytonew.bugzooky.parity.runner;

/** The result of one scenario against one driver. */
public enum Verdict {
    /** Behaves as the scenario says. */
    PASS,
    /** Behaves differently, or the run broke (the detail says which). */
    FAIL,
    /** The driver can't do a step yet: counts against coverage, not against the parity score. */
    NOT_COVERED
}
