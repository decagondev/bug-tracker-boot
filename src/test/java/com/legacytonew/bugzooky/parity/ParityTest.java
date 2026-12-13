package com.legacytonew.bugzooky.parity;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import com.legacytonew.bugzooky.parity.driver.ActiveDrivers;
import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.report.BehaviourInventory;
import com.legacytonew.bugzooky.parity.report.Scorecard;
import com.legacytonew.bugzooky.parity.report.ScorecardWriter;
import com.legacytonew.bugzooky.parity.runner.ParityRunner;
import com.legacytonew.bugzooky.parity.runner.ScenarioResult;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalogs;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/**
 * The parity suite: every scenario in the catalogue against every active driver, on the app this
 * build starts, then the scorecard in {@code target/parity/} (scorecard.json and scorecard.md).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles(TestResetController.PROFILE)
class ParityTest {

    private static final List<ScenarioResult> RESULTS = Collections.synchronizedList(new ArrayList<>());
    private static List<DriverFactory> drivers = List.of();

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path}")
    private String contextPath;

    @Test
    void catalogueMatchesTheParityMatrix() {
        assertThat(Scorecard.problems(BehaviourInventory.load(), ScenarioCatalogs.all())).isEmpty();
        assertThat(Scorecard.unassertedDeviations(BehaviourInventory.load(), ScenarioCatalogs.all())).isEmpty();
    }

    @TestFactory
    Stream<DynamicNode> scenarios() {
        drivers = ActiveDrivers.embedded(URI.create("http://localhost:" + port + contextPath));
        return ParityRunner.dynamicTests(ScenarioCatalogs.all(), drivers, RESULTS::add);
    }

    @AfterAll
    static void writeScorecard() {
        Scorecard card = Scorecard.build(BehaviourInventory.load(), drivers, ScenarioCatalogs.all(),
                List.copyOf(RESULTS), Clock.systemUTC());
        ScorecardWriter.write(card, ScorecardWriter.DEFAULT_DIR);
        if (RESULTS.size() == drivers.size() * ScenarioCatalogs.all().size()) { // the whole catalogue ran (not -Dtest=…#one)
            assertThat(Scorecard.matrixDisagreements(BehaviourInventory.load(), drivers, card))
                    .as("the parity matrix's driver columns, against this run (update docs/parity-matrix.md)").isEmpty();
        }
    }
}
