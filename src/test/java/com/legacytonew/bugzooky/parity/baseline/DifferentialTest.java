package com.legacytonew.bugzooky.parity.baseline;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import com.legacytonew.bugzooky.parity.baseline.Differential.Kind;
import com.legacytonew.bugzooky.parity.runner.ScenarioResult;
import com.legacytonew.bugzooky.parity.runner.Verdict;
import org.junit.jupiter.api.Test;
import java.net.URI;

class DifferentialTest {

    private static ScenarioResult result(String name, Verdict verdict, String defect, String deviation) {
        return new ScenarioResult(name, List.of("BHV-001"), "baseline", verdict,
                verdict == Verdict.PASS ? null : "differs", defect, deviation, 1);
    }

    @Test
    void sortsEveryResult() {
        Differential d = Differential.of(List.of(
                result("matches", Verdict.PASS, null, null),
                result("asserts a legacy defect", Verdict.PASS, "BUG-009", null),
                result("new behaviour", Verdict.FAIL, null, "DEV-001"),
                result("original can't", Verdict.FAIL, null, null),
                result("not covered", Verdict.NOT_COVERED, null, null),
                result("the API's own", Verdict.NOT_APPLICABLE, null, "DEV-037")),
                Map.of("original can't", "BUG-021"));

        assertThat(d.rows()).extracting(Differential.Row::kind).containsExactly(
                Kind.MATCH, Kind.MATCH, Kind.DEVIATION, Kind.KNOWN_GAP, Kind.NOT_COVERED, Kind.NOT_APPLICABLE);
        assertThat(d.problems()).isEmpty();
    }

    @Test
    void aDifferenceNobodyExplainedIsAProblem() {
        Differential d = Differential.of(List.of(result("drifted", Verdict.FAIL, null, null)), Map.of());

        assertThat(d.problems()).singleElement().extracting(Differential.Row::kind).isEqualTo(Kind.UNEXPLAINED);
    }

    @Test
    void aLegacyDefectScenarioMustMatchTheOriginal() {
        Differential d = Differential.of(List.of(result("defect", Verdict.FAIL, "BUG-023", null)), Map.of());

        assertThat(d.problems()).singleElement().extracting(Differential.Row::kind).isEqualTo(Kind.UNEXPLAINED);
    }

    @Test
    void aListedGapThatMatchesIsOutOfDate() {
        Differential d = Differential.of(List.of(result("fixed now", Verdict.PASS, null, null)),
                Map.of("fixed now", "RISK-005"));

        assertThat(d.problems()).singleElement().extracting(Differential.Row::kind).isEqualTo(Kind.STALE_GAP);
    }

    @Test
    void reportsGapsForScenariosThatNoLongerExist() {
        Differential d = Differential.of(List.of(result("a", Verdict.PASS, null, null)), Map.of("renamed", "BUG-021"));

        assertThat(d.unusedGaps(Map.of("renamed", "BUG-021"))).containsExactly("renamed");
    }

    @Test
    void theReportCountsEachKindAndListsEveryDifference() {
        Differential d = Differential.of(List.of(
                result("matches", Verdict.PASS, null, null),
                result("new behaviour", Verdict.FAIL, null, "DEV-001")), Map.of());

        assertThat(d.markdown("http://x/examples")).contains("| MATCH | 1 |").contains("| DEVIATION | 1 |")
                .contains("| new behaviour | DEVIATION | DEV-001 |").doesNotContain("| matches |");
    }

    @Test
    void theBaselineDriverResetsAndRestartsByRestartingTheApp() {
        AtomicInteger restarts = new AtomicInteger();
        BaselineDriver driver = new BaselineDriver(URI.create("http://localhost:18080/examples"), restarts::incrementAndGet);

        driver.resetToSeed();
        driver.restart();

        assertThat(restarts).hasValue(2);
        assertThat(driver.matrixColumn()).isEqualTo("HTML");
        assertThat(driver.description()).contains("baseline/wave-0");
    }
}
