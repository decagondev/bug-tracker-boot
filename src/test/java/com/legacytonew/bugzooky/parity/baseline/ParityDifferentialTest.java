package com.legacytonew.bugzooky.parity.baseline;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.legacytonew.bugzooky.parity.runner.ParityRunner;
import com.legacytonew.bugzooky.parity.runner.ScenarioResult;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalogs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * The differential run (GR-16, BUG-025): every scenario against the untouched original app. Start it
 * with {@code scripts/baseline.sh start}, then run this with
 * {@code -Dparity.baseline=http://localhost:18080/examples}. Each scenario restarts the baseline to
 * reset it, so the run takes about 50 minutes. The report goes to
 * {@code target/parity/differential.md}; the run fails on a difference nobody explained. Add
 * {@code -Dparity.only=<regex>} to run only the scenarios whose name or behaviours match.
 */
@EnabledIfSystemProperty(named = "parity.baseline", matches = "https?://.+")
class ParityDifferentialTest {

    private static final String PEOPLE_FORM = "BUG-021: the baseline war has no JavaMail, so saving the people "
            + "form cuts the connection (fixed in our build in W1.S8)";
    private static final String CUT_CONNECTION = "RISK-005: the original cuts the connection where an unhandled "
            + "error should give HTTP 500";

    /**
     * Scenarios the original app can't pass, and why. Keep it exact: a listed scenario that matches
     * fails the run, so the list can't go stale.
     */
    static final Map<String, String> KNOWN_GAPS = Map.of(
            "BHV-014 A person added on the admin page can't log in: server error", PEOPLE_FORM,
            "BHV-039 A new person's fields are validated", PEOPLE_FORM,
            "BHV-039 Existing people are validated on the same save", PEOPLE_FORM,
            "BHV-039 A valid new person is added without a password", PEOPLE_FORM,
            "BHV-040 Deleting a person who owns bugs keeps them as owner", PEOPLE_FORM,
            "BHV-031 Downloading from a bug with no attachments is a server error", CUT_CONNECTION,
            "BHV-031 Downloading past the last attachment is a server error", CUT_CONNECTION,
            "BHV-045 The source viewer fails on a missing file", CUT_CONNECTION);

    private static boolean selected(com.legacytonew.bugzooky.parity.scenario.Scenario<?> scenario) {
        String only = System.getProperty("parity.only");
        if (only == null) {
            return true;
        }
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(only);
        return p.matcher(scenario.name()).find() || scenario.behaviours().stream().anyMatch(b -> p.matcher(b).find());
    }

    @Test
    void everyScenarioMatchesTheOriginalOrTheDifferenceIsExplained() throws IOException {
        URI root = URI.create(System.getProperty("parity.baseline"));
        BaselineDriver driver = new BaselineDriver(root);
        List<ScenarioResult> results = new ArrayList<>();
        try {
            ScenarioCatalogs.all().stream().filter(ParityDifferentialTest::selected)
                    .forEach(s -> results.add(ParityRunner.run(s, driver)));
        } finally {
            BaselineApp.stop();
        }

        Differential differential = Differential.of(results, KNOWN_GAPS);
        Path report = Path.of("target", "parity", "differential.md");
        Files.createDirectories(report.getParent());
        Files.writeString(report, differential.markdown(root.toString()));

        if (System.getProperty("parity.only") == null) {
            assertThat(differential.unusedGaps(KNOWN_GAPS)).as("gaps listed for scenarios that didn't run").isEmpty();
        }
        assertThat(results).as("scenarios run").isNotEmpty();
        assertThat(differential.problems()).as("see " + report).isEmpty();
    }
}
