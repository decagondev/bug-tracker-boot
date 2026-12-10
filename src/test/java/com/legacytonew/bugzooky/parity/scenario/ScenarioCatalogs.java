package com.legacytonew.bugzooky.parity.scenario;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Every catalogue {@code ParityTest} runs. Empty until the golden scenarios arrive
 * (W1.S8 identity and access, W1.S9 bugs and attachments, W1.S10 the rest).
 */
public final class ScenarioCatalogs {

    private static final List<ScenarioCatalog> CATALOGS = List.of();

    private ScenarioCatalogs() {
    }

    public static List<Scenario<?>> all() {
        return CATALOGS.stream().flatMap(c -> c.scenarios().stream()).collect(Collectors.toList());
    }

}
