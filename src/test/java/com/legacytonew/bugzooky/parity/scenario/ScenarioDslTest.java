package com.legacytonew.bugzooky.parity.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.legacytonew.bugzooky.parity.fake.ExampleScenarios;
import org.junit.jupiter.api.Test;

class ScenarioDslTest {

    @Test
    void scenarioRecordsItsParts() {
        Scenario<?> s = ExampleScenarios.SHORT_DESCRIPTION_REQUIRED;

        assertThat(s.name()).isEqualTo("BHV-023 Short description is required");
        assertThat(s.behaviours()).containsExactly("BHV-023", "BHV-029");
        assertThat(s.givens()).extracting(Given::description).containsExactly("golden seed", "logged in as scooby");
        assertThat(s.expectations()).extracting(Expectation::description).containsExactly(
                "lands on BUG_FORM",
                "field error on SHORT_DESCRIPTION: \"Short Description is a required field\"",
                "bug 1 unchanged");
        assertThat(s.knownLegacyDefect()).isEmpty();
        assertThat(ExampleScenarios.WRONG_PASSWORD.knownLegacyDefect()).hasValue("BUG-008");
    }

    /** W6.S10, ADR-017: a scenario runs in every column, in one only, or in all but those a deviation replaces it in. */
    @Test
    void aScenarioSaysWhichColumnsItRunsIn() {
        Scenario<?> everywhere = ExampleScenarios.WRONG_PASSWORD;
        Scenario<?> apiOnly = Scenario.scenario("BHV-005", "x").onlyIn("API").when(c -> null).then(Expectations.that("a", o -> true));
        Scenario<?> notInApi = Scenario.scenario("BHV-005", "y").exceptIn("API", "DEV-037").exceptIn("SPA", "DEV-040")
                .when(c -> null).then(Expectations.that("a", o -> true)).and(Expectations.that("b", o -> true));

        assertThat(everywhere.runsOn("HTML")).isTrue();
        assertThat(everywhere.runsOn(null)).isTrue();
        assertThat(everywhere.onlyIn()).isEmpty();
        assertThat(apiOnly.runsOn("API")).isTrue();
        assertThat(apiOnly.runsOn("HTML")).isFalse();
        assertThat(apiOnly.runsOn(null)).isFalse();
        assertThat(apiOnly.onlyIn()).containsExactly("API");
        assertThat(notInApi.runsOn("HTML")).isTrue();
        assertThat(notInApi.runsOn(null)).isTrue();
        assertThat(notInApi.runsOn("API")).isFalse();
        assertThat(notInApi.runsOn("SPA")).isFalse();
        assertThat(notInApi.exceptIn()).containsEntry("API", "DEV-037").containsEntry("SPA", "DEV-040");
        assertThatThrownBy(() -> Scenario.scenario("BHV-005", "x").onlyIn("API").exceptIn("SPA", "DEV-037"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> Scenario.scenario("BHV-005", "x").exceptIn("SPA", "DEV-037").onlyIn("API"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> Scenario.scenario("BHV-005", "x").exceptIn("SPA", "BUG-008"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aDeviationsScenarioCanBeForTheApiAndTheAppBoth() {
        Scenario<?> both = Scenario.scenario("BHV-004", "x").onlyIn("API").onlyIn("SPA").when(c -> null)
                .then(Expectations.that("a", o -> true));

        assertThat(both.onlyIn()).containsExactly("API", "SPA");
        assertThat(both.runsOn("API")).isTrue();
        assertThat(both.runsOn("SPA")).isTrue();
        assertThat(both.runsOn("HTML")).isFalse();
        assertThat(both.runsOn(null)).isFalse();
    }

    @Test
    void aScenarioCanImplementADeviationButNotAlsoAssertTheDefect() {
        Scenario<?> s = Scenario.scenario("BHV-005", "Wrong password names the reason").implementsDeviation("DEV-001")
                .when(c -> null).then(Expectations.that("anything", o -> true));

        assertThat(s.deviation()).hasValue("DEV-001");
        assertThat(s.knownLegacyDefect()).isEmpty();
        assertThat(ExampleScenarios.WRONG_PASSWORD.deviation()).isEmpty();
        assertThatThrownBy(() -> Scenario.scenario("BHV-005", "x").implementsDeviation("BUG-008"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Scenario.scenario("BHV-005", "x").knownLegacyDefect("BUG-008").implementsDeviation("DEV-001"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> Scenario.scenario("BHV-005", "x").implementsDeviation("DEV-001").knownLegacyDefect("BUG-008"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void andReturnsANewScenario() {
        Scenario<?> base = ExampleScenarios.WRONG_PASSWORD;
        Scenario<?> more = ExampleScenarios.WRONG_PASSWORD.and(Expectations.that("anything", o -> true));

        assertThat(base.expectations()).hasSize(1);
        assertThat(more.expectations()).hasSize(2);
    }

    @Test
    void idsAreChecked() {
        assertThatThrownBy(() -> Scenario.scenario("BHV-5", "x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Scenario.scenario("BHV-005", "x").alsoCovers("DEV-001"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Scenario.scenario("BHV-005", "x").knownLegacyDefect("8"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
