package com.legacytonew.bugzooky.parity.driver;

/** One implementation under test (Stripes HTML, Thymeleaf HTML, REST API, React SPA). */
public interface DriverFactory {

    /** Short column name for the scorecard, e.g. {@code html}, {@code rest}, {@code spa}. */
    String name();

    /** What it drives and where, e.g. "Stripes forms over HTTP at http://localhost:8080/examples". */
    String description();

    /** Opens a new session (a new browser, in effect). */
    ParityDriver open();

    /** Puts the implementation's data back to the golden seed; throws {@link NotCovered} if it can't. */
    void resetToSeed();
}
