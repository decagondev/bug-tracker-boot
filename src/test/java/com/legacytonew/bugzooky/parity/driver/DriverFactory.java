package com.legacytonew.bugzooky.parity.driver;

/** One implementation under test (Stripes HTML, Thymeleaf HTML, REST API, React SPA). */
public interface DriverFactory {

    /** Short column name for the scorecard, e.g. {@code html}, {@code rest}, {@code spa}. */
    String name();

    /**
     * The parity-matrix column this driver fills (HTML, API or SPA), or null. A behaviour marked ➖
     * in that column is not applicable to the driver and isn't scored.
     */
    default String matrixColumn() {
        return null;
    }

    /**
     * Restarts the application under test, losing whatever it keeps in memory (BHV-046). Most
     * drivers can't; the differential run's baseline factory can.
     */
    default void restart() {
        throw new NotCovered(name() + " can't restart the application");
    }

    /**
     * Whether the scenarios compare this driver's wording (W6.S10, ADR-017): the pages' messages are the
     * legacy app's and part of parity; the API words its own, pinned by its golden files, so for it the
     * scenarios check which fields are refused and not how the refusal reads.
     */
    default boolean checksPresentation() {
        return true;
    }

    /** What it drives and where, e.g. "Stripes forms over HTTP at http://localhost:8080/examples". */
    String description();

    /** Opens a new session (a new browser, in effect). */
    ParityDriver open();

    /** Puts the implementation's data back to the golden seed; throws {@link NotCovered} if it can't. */
    void resetToSeed();
}
