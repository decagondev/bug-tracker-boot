package com.legacytonew.bugzooky.parity.external;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import com.legacytonew.bugzooky.parity.driver.rest.RestApiDriver;
import com.legacytonew.bugzooky.parity.report.BehaviourInventory;
import com.legacytonew.bugzooky.parity.report.Scorecard;
import com.legacytonew.bugzooky.parity.report.ScorecardWriter;
import com.legacytonew.bugzooky.parity.runner.ParityRunner;
import com.legacytonew.bugzooky.parity.runner.ScenarioResult;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalogs;
import com.legacytonew.bugzooky.support.WebClient;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * The parity harness's External mode (W9.S6, quality-strategy 4.3): every scenario through the REST driver
 * against an app that is already running somewhere, such as the container image, named by
 * {@code -Dparity.external=http://host:port/examples}. Nothing is started here.
 * <p>
 * The scenarios put the data back to the seed before each one, so the environment must be one whose data
 * can be thrown away, started with the {@code test} profile beside its own (which adds the seed and the
 * reset hook). A real environment has neither: check that one with the read-only smoke checks
 * ({@code scripts/smoke.sh <url> --read-only}). The scorecard goes to {@code target/parity/external}.
 */
@EnabledIfSystemProperty(named = "parity.external", matches = "https?://.+")
class ExternalParityTest {

    /** Where this run's scorecard goes, beside the embedded run's. */
    static final Path SCORECARD_DIR = ScorecardWriter.DEFAULT_DIR.resolve("external");

    private static final List<ScenarioResult> RESULTS = Collections.synchronizedList(new ArrayList<>());

    static URI contextRoot() {
        return URI.create(System.getProperty("parity.external").replaceAll("/+$", ""));
    }

    private static RestApiDriver driver() {
        return new RestApiDriver(contextRoot(), true);
    }

    @BeforeAll
    static void theEnvironmentCanBeReset() {
        int reset = new WebClient(contextRoot()).post(TestResetController.PATH).status();

        assertThat(reset).as(contextRoot() + " has no reset hook, so the scenarios can't start from the seed. Run a "
                + "throwaway environment with the test profile beside its own, or check a real one with "
                + "scripts/smoke.sh --read-only").isEqualTo(204);
    }

    @AfterAll
    static void writeTheScorecard() {
        if (!RESULTS.isEmpty()) {
            ScorecardWriter.write(Scorecard.build(BehaviourInventory.load(), List.of(driver()), ScenarioCatalogs.all(),
                    List.copyOf(RESULTS), Clock.systemUTC()), SCORECARD_DIR);
        }
    }

    @TestFactory
    Stream<DynamicNode> scenarios() {
        return ParityRunner.dynamicTests(ScenarioCatalogs.all(), List.of(driver()), RESULTS::add);
    }
}
