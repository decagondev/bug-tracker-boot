package com.legacytonew.bugzooky.parity.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.fake.ExampleScenarios;
import com.legacytonew.bugzooky.parity.fake.FakeBugzooky;
import com.legacytonew.bugzooky.parity.runner.ParityRunner;
import com.legacytonew.bugzooky.parity.scenario.Scenario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScorecardTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC);

    private final List<Scenario<?>> examples = new ExampleScenarios().scenarios();
    private final List<DriverFactory> drivers = List.of(FakeBugzooky.correct(), FakeBugzooky.broken(), FakeBugzooky.identityOnly());

    @Test
    void cellsAndScoresFollowTheFormula() {
        Scorecard card = build(BehaviourInventory.load());

        assertThat(card.behaviours()).hasSize(55);
        assertThat(row(card, "BHV-005").cells()).containsEntry("fake", Cell.PASS).containsEntry("broken", Cell.FAIL)
                .containsEntry("partial", Cell.PASS);
        assertThat(row(card, "BHV-029").cells()).as("covered via alsoCovers").containsEntry("fake", Cell.PASS)
                .containsEntry("partial", Cell.NOT_COVERED);
        assertThat(row(card, "BHV-030").cells()).containsEntry("fake", Cell.NOT_COVERED);
        assertThat(row(card, "BHV-040").scenarios()).isEmpty();

        // fake: BHV-005, 006, 017, 023, 029 pass; the other 49 aren't covered.
        assertThat(summary(card, "fake")).isEqualTo(new Scorecard.DriverSummary("fake", 55, 5, 0, 0, 50, 0, 1.0, 4, 5));
        assertThat(summary(card, "broken")).isEqualTo(new Scorecard.DriverSummary("broken", 55, 4, 1, 0, 50, 0, 0.8, 4, 5));
        assertThat(summary(card, "partial")).isEqualTo(new Scorecard.DriverSummary("partial", 55, 2, 0, 0, 53, 0, 1.0, 2, 5));
        assertThat(card.problems()).isEmpty();
        assertThat(card.generatedAt()).isEqualTo("2026-12-10T12:00:00Z");
    }

    @Test
    void approvedDeviationIsShownAndLeftOutOfTheScore() {
        BehaviourInventory inventory = BehaviourInventory.parse(String.join("\n",
                "| BHV-005 | Login | Wrong password | DEV-001 | S3 | ⬜ | ⬜ | ⬜ | ⬜ |",
                "| BHV-006 | Login | Valid login | Preserve | S4 | ⬜ | ⬜ | ⬜ | ⬜ |",
                "| DEV-001 | BHV-005 | Show the message | BUG-008 | W1.S14 | Approved |"));

        Scorecard card = build(inventory);

        assertThat(row(card, "BHV-005").cells()).containsEntry("broken", Cell.DEVIATION);
        assertThat(summary(card, "broken")).returns(1, Scorecard.DriverSummary::deviations)
                .returns(0, Scorecard.DriverSummary::failed).returns(1.0, Scorecard.DriverSummary::score);
        assertThat(card.problems()).as("example scenarios cite behaviours this small inventory lacks")
                .anyMatch(p -> p.contains("BHV-023"));
    }

    @Test
    void scenariosThatImplementADeviationMustMatchTheLedger() {
        Scenario<?> implementing = Scenario.scenario("BHV-005", "Wrong password names the reason")
                .implementsDeviation("DEV-001").when(c -> null)
                .then(com.legacytonew.bugzooky.parity.scenario.Expectations.that("anything", o -> true));
        Scenario<?> other = Scenario.scenario("BHV-006", "Wrong behaviour").implementsDeviation("DEV-001").when(c -> null)
                .then(com.legacytonew.bugzooky.parity.scenario.Expectations.that("anything", o -> true));
        String rows = String.join("\n",
                "| BHV-005 | Login | Wrong password | DEV-001 | S3 | ⬜ | ⬜ | ⬜ | ⬜ |",
                "| BHV-006 | Login | Valid login | Preserve | S4 | ⬜ | ⬜ | ⬜ | ⬜ |");

        assertThat(Scorecard.problems(BehaviourInventory.parse(rows + "\n| DEV-001 | BHV-005 | Show it | BUG-008 | W1.S14 | Implemented |"),
                List.of(implementing))).isEmpty();
        assertThat(Scorecard.problems(BehaviourInventory.parse(rows + "\n| DEV-001 | BHV-005 | Show it | BUG-008 | W1.S14 | Approved |"),
                List.of(implementing))).singleElement().asString().contains("which is Approved, not Implemented");
        assertThat(Scorecard.problems(BehaviourInventory.parse(rows), List.of(implementing)))
                .singleElement().asString().contains("isn't in the deviation ledger");
        assertThat(Scorecard.problems(BehaviourInventory.parse(rows + "\n| DEV-001 | BHV-005 | Show it | BUG-008 | W1.S14 | Implemented |"),
                List.of(implementing, other))).singleElement().asString().contains("doesn't list BHV-006");
        BehaviourInventory implemented = BehaviourInventory.parse(rows + "\n| DEV-001 | BHV-005 | Show it | BUG-008 | W1.S14 | Implemented |");
        assertThat(Scorecard.unassertedDeviations(implemented, List.of()))
                .containsExactly("DEV-001 is Implemented but no scenario asserts it");
        assertThat(Scorecard.unassertedDeviations(implemented, List.of(implementing))).isEmpty();
    }

    @Test
    void writesJsonAndMarkdown(@TempDir Path dir) throws Exception {
        ScorecardWriter.write(build(BehaviourInventory.load()), dir);

        JsonNode json = new ObjectMapper().readTree(dir.resolve("scorecard.json").toFile());
        assertThat(json.at("/summaries/1/driver").asText()).isEqualTo("broken");
        assertThat(json.at("/summaries/1/score").asDouble()).isEqualTo(0.8);
        assertThat(json.at("/behaviours/4/cells/broken").asText()).isEqualTo("FAIL");
        assertThat(json.at("/scenarios").size()).isEqualTo(15);

        String md = Files.readString(dir.resolve("scorecard.md"));
        assertThat(md).contains("| fake | 100.0 % | 5 | 0 | 0 | 50 | 0 | 4 / 5 |")
                .contains("| broken | 80.0 % | 4 | 1 | 0 | 50 | 0 | 4 / 5 |")
                .contains("| BHV-005 | Login | DEV-001 | ✅ | ❌ | ✅ | 1 |")
                .contains("### BHV-005 Wrong password is refused [broken]")
                .contains("- BUG-008: BHV-005 Wrong password is refused [broken] ❌")
                .doesNotContain("## Catalogue problems");
    }

    @Test
    void implementedDeviationsAreListedInTheMarkdown() {
        BehaviourInventory inventory = BehaviourInventory.parse(String.join("\n",
                "| BHV-005 | Login | Wrong password | DEV-001 | S3 | ⬜ | ⬜ | ⬜ | ⬜ |",
                "| DEV-001 | BHV-005 | Show it | BUG-008 | W1.S14 | Implemented |"));
        var result = new com.legacytonew.bugzooky.parity.runner.ScenarioResult("BHV-005 Wrong password names the reason",
                List.of("BHV-005"), "html", com.legacytonew.bugzooky.parity.runner.Verdict.PASS, null, null, "DEV-001", 3);
        DriverFactory html = new DriverFactory() {
            public String name() { return "html"; }
            public String description() { return "deviation test"; }
            public com.legacytonew.bugzooky.parity.driver.ParityDriver open() { throw new UnsupportedOperationException(); }
            public void resetToSeed() { }
        };

        String md = ScorecardWriter.markdown(Scorecard.build(inventory, List.of(html), List.of(), List.of(result), CLOCK));

        assertThat(md).contains("## Deviations implemented")
                .contains("- DEV-001: BHV-005 Wrong password names the reason [html] ✅")
                .doesNotContain("## Known legacy defects");
    }

    @Test
    void notApplicableFollowsTheDriversMatrixColumn() {
        DriverFactory html = new DriverFactory() {
            public String name() { return "html"; }
            public String matrixColumn() { return "HTML"; }
            public String description() { return "column test"; }
            public com.legacytonew.bugzooky.parity.driver.ParityDriver open() { throw new UnsupportedOperationException(); }
            public void resetToSeed() { }
        };
        Scorecard card = Scorecard.build(BehaviourInventory.load(), List.of(html), examples, List.of(), CLOCK);

        // BHV-018 (shift-click range selection) and BHV-047 (plain-text passwords) are ➖ for HTML.
        assertThat(row(card, "BHV-018").cells()).containsEntry("html", Cell.NOT_APPLICABLE);
        assertThat(row(card, "BHV-047").cells()).containsEntry("html", Cell.NOT_APPLICABLE);
        assertThat(row(card, "BHV-052").cells()).as("only a crafted request can do it").containsEntry("html", Cell.NOT_APPLICABLE);
        assertThat(row(card, "BHV-017").cells()).containsEntry("html", Cell.NOT_COVERED);
        assertThat(summary(card, "html")).returns(3, Scorecard.DriverSummary::notApplicable)
                .returns(52, Scorecard.DriverSummary::notCovered).returns(null, Scorecard.DriverSummary::score);
    }

    @Test
    void noDriversStillListsEveryBehaviour() {
        Scorecard card = Scorecard.build(BehaviourInventory.load(), List.of(), examples, List.of(), CLOCK);

        assertThat(card.behaviours()).hasSize(55).allSatisfy(b -> assertThat(b.cells()).isEmpty());
        assertThat(ScorecardWriter.markdown(card)).contains("No drivers are active yet").contains("| BHV-050 |").contains("| BHV-052 |").contains("| BHV-053 |").contains("| BHV-054 |").contains("| BHV-055 |");
    }

    private Scorecard build(BehaviourInventory inventory) {
        return Scorecard.build(inventory, drivers, examples, ParityRunner.runAll(examples, drivers), CLOCK);
    }

    private static Scorecard.BehaviourRow row(Scorecard card, String id) {
        return card.behaviours().stream().filter(b -> b.id().equals(id)).findFirst().orElseThrow();
    }

    private static Scorecard.DriverSummary summary(Scorecard card, String driver) {
        return card.summaries().stream().filter(s -> s.driver().equals(driver)).findFirst().orElseThrow();
    }
}
