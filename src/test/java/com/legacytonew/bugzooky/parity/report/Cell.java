package com.legacytonew.bugzooky.parity.report;

/** One behaviour × driver cell of the scorecard. */
public enum Cell {
    PASS("✅"), FAIL("❌"), DEVIATION("⚖️"), NOT_COVERED("⬜"), NOT_APPLICABLE("➖");

    private final String symbol;

    Cell(String symbol) {
        this.symbol = symbol;
    }

    public String symbol() {
        return symbol;
    }
}
