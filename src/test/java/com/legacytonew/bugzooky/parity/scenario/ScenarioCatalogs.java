package com.legacytonew.bugzooky.parity.scenario;

import java.util.List;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.parity.scenarios.AdminScenarios;
import com.legacytonew.bugzooky.parity.scenarios.AttachmentScenarios;
import com.legacytonew.bugzooky.parity.scenarios.BugScenarios;
import com.legacytonew.bugzooky.parity.scenarios.BulkScenarios;
import com.legacytonew.bugzooky.parity.scenarios.CrossCuttingScenarios;
import com.legacytonew.bugzooky.parity.scenarios.IdentityScenarios;

/**
 * Every catalogue {@code ParityTest} runs: identity and access (W1.S8), bugs and attachments
 * (W1.S9), bulk, administration and cross-cutting behaviours (W1.S10).
 */
public final class ScenarioCatalogs {

    private static final List<ScenarioCatalog> CATALOGS = List.of(new IdentityScenarios(), new BugScenarios(), new AttachmentScenarios(),
            new BulkScenarios(), new AdminScenarios(), new CrossCuttingScenarios());

    private ScenarioCatalogs() {
    }

    public static List<Scenario<?>> all() {
        return CATALOGS.stream().flatMap(c -> c.scenarios().stream()).collect(Collectors.toList());
    }

}
