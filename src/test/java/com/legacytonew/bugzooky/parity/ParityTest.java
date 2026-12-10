package com.legacytonew.bugzooky.parity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import com.legacytonew.bugzooky.parity.driver.ActiveDrivers;
import com.legacytonew.bugzooky.parity.report.BehaviourInventory;
import com.legacytonew.bugzooky.parity.report.Scorecard;
import com.legacytonew.bugzooky.parity.report.ScorecardWriter;
import com.legacytonew.bugzooky.parity.runner.ParityRunner;
import com.legacytonew.bugzooky.parity.runner.ScenarioResult;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalogs;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/**
 * The parity suite: every scenario in the catalogue against every active driver, then the
 * scorecard in {@code target/parity/} (scorecard.json and scorecard.md).
 */
class ParityTest {

    private static final List<ScenarioResult> RESULTS = Collections.synchronizedList(new ArrayList<>());

    @Test
    void catalogueMatchesTheParityMatrix() {
        assertThat(Scorecard.problems(BehaviourInventory.load(), ScenarioCatalogs.all())).isEmpty();
    }

    @TestFactory
    Stream<DynamicNode> scenarios() {
        return ParityRunner.dynamicTests(ScenarioCatalogs.all(), ActiveDrivers.all(), RESULTS::add);
    }

    @AfterAll
    static void writeScorecard() {
        Scorecard card = Scorecard.build(BehaviourInventory.load(), ActiveDrivers.all(), ScenarioCatalogs.all(),
                List.copyOf(RESULTS), Clock.systemUTC());
        ScorecardWriter.write(card, ScorecardWriter.DEFAULT_DIR);
    }
}
