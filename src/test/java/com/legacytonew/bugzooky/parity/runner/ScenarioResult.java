package com.legacytonew.bugzooky.parity.runner;

import java.util.List;

/**
 * One scenario run against one driver.
 *
 * @param detail why it failed or wasn't covered; null when it passed
 * @param knownLegacyDefect the bug the scenario asserts on purpose (BUG-nnn), or null
 */
public record ScenarioResult(String scenario, List<String> behaviours, String driver, Verdict verdict,
                             String detail, String knownLegacyDefect, long millis) {

    public ScenarioResult {
        behaviours = List.copyOf(behaviours);
    }
}
