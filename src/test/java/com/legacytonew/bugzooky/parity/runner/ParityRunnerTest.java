package com.legacytonew.bugzooky.parity.runner;

import static com.legacytonew.bugzooky.parity.scenario.Expectations.fieldError;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.landedOn;
import static com.legacytonew.bugzooky.parity.scenario.Givens.goldenSeed;
import static com.legacytonew.bugzooky.parity.scenario.Givens.loggedInAs;
import static com.legacytonew.bugzooky.parity.scenario.Scenario.scenario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.driver.Field;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.parity.fake.ExampleScenarios;
import com.legacytonew.bugzooky.parity.fake.FakeBugzooky;
import com.legacytonew.bugzooky.parity.scenario.Scenario;
import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;
import org.opentest4j.TestAbortedException;

class ParityRunnerTest {

    private final List<Scenario<?>> examples = new ExampleScenarios().scenarios();

    @Test
    void correctDriverPassesWhatItSupports() {
        assertThat(verdicts(FakeBugzooky.correct())).containsExactly(
                "BHV-006 Valid login lands on the bug list=PASS",
                "BHV-005 Wrong password is refused=PASS",
                "BHV-023 Short description is required=PASS",
                "BHV-017 The list shows the five seed bugs=PASS",
                "BHV-030 A download returns the exact bytes=NOT_COVERED");
    }

    @Test
    void brokenDriverFailsTheScenarioThatCatchesIt() {
        assertThat(verdicts(FakeBugzooky.broken())).contains(
                "BHV-005 Wrong password is refused=FAIL",
                "BHV-006 Valid login lands on the bug list=PASS");

        ScenarioResult wrongPassword = ParityRunner.run(ExampleScenarios.WRONG_PASSWORD, FakeBugzooky.broken());
        assertThat(wrongPassword.detail()).contains("expected: lands on LOGIN").contains("BUG_LIST");
        assertThat(wrongPassword.knownLegacyDefect()).isEqualTo("BUG-008");
        assertThat(wrongPassword.driver()).isEqualTo("broken");
    }

    @Test
    void missingPortIsNotCoveredNotFailed() {
        assertThat(verdicts(FakeBugzooky.identityOnly())).containsExactly(
                "BHV-006 Valid login lands on the bug list=PASS",
                "BHV-005 Wrong password is refused=PASS",
                "BHV-023 Short description is required=NOT_COVERED",
                "BHV-017 The list shows the five seed bugs=NOT_COVERED",
                "BHV-030 A download returns the exact bytes=NOT_COVERED");
        assertThat(ParityRunner.run(ExampleScenarios.LIST_SHOWS_SEED, FakeBugzooky.identityOnly()).detail())
                .isEqualTo("partial has no BugDriver");
    }

    @Test
    void everyFailedExpectationIsReported() {
        Scenario<?> twoWrong = scenario("BHV-023", "Two wrong expectations")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> c.bugs().save(com.legacytonew.bugzooky.parity.driver.BugForm.edit(1).shortDescription("")))
                .then(landedOn(Screen.ADMIN))
                .and(fieldError(Field.USERNAME, "nope"));

        ScenarioResult result = ParityRunner.run(twoWrong, FakeBugzooky.correct());

        assertThat(result.verdict()).isEqualTo(Verdict.FAIL);
        assertThat(result.detail()).contains("expected: lands on ADMIN").contains("expected: field error on USERNAME");
    }

    @Test
    void aFailedGivenOrAnErrorFailsTheScenario() {
        Scenario<?> badGiven = scenario("BHV-006", "Unknown user").given(loggedInAs("nobody"))
                .when(c -> c.identity().logout()).then(landedOn(Screen.EXIT));
        Scenario<?> throwing = scenario("BHV-017", "Not logged in").given(goldenSeed())
                .when(c -> c.bugs().list()).then(landedOnNothing());

        assertThat(ParityRunner.run(badGiven, FakeBugzooky.correct()))
                .returns(Verdict.FAIL, ScenarioResult::verdict)
                .extracting(ScenarioResult::detail).asString().contains("No seed person nobody");
        assertThat(ParityRunner.run(throwing, FakeBugzooky.correct()))
                .returns(Verdict.FAIL, ScenarioResult::verdict)
                .extracting(ScenarioResult::detail).asString().startsWith("error: java.lang.IllegalStateException: not logged in");
    }

    @Test
    void givensRunInOrderOnAFreshSession() {
        FakeBugzooky fake = FakeBugzooky.correct();
        ParityRunner.run(ExampleScenarios.VALID_LOGIN, fake);
        ParityRunner.run(ExampleScenarios.VALID_LOGIN, fake);
        assertThat(fake.resets()).isEqualTo(2);
        // A new session per run: the second scenario isn't logged in by the first.
        Scenario<?> anonymous = scenario("BHV-001", "Anonymous user is sent to login")
                .when(c -> c.identity().open(Screen.ADMIN)).then(landedOn(Screen.LOGIN));
        assertThat(ParityRunner.run(anonymous, fake).verdict()).isEqualTo(Verdict.PASS);
    }

    @Test
    void dynamicTestsMapVerdictsToJUnitAndFeedTheSink() throws Throwable {
        List<ScenarioResult> sink = new ArrayList<>();
        List<DynamicNode> containers = ParityRunner.dynamicTests(examples,
                List.of(FakeBugzooky.correct(), FakeBugzooky.broken()), sink::add).collect(Collectors.toList());

        assertThat(containers).extracting(DynamicNode::getDisplayName)
                .containsExactly("fake: in-memory fake (fake)", "broken: in-memory fake (broken)");
        List<DynamicTest> broken = ((DynamicContainer) containers.get(1)).getChildren()
                .map(DynamicTest.class::cast).collect(Collectors.toList());
        assertThat(broken).extracting(DynamicNode::getDisplayName).first().isEqualTo("BHV-006 Valid login lands on the bug list");

        broken.get(0).getExecutable().execute();
        assertThatThrownBy(() -> broken.get(1).getExecutable().execute()).isInstanceOf(AssertionFailedError.class)
                .hasMessageContaining("BHV-005 Wrong password is refused [broken]");
        assertThatThrownBy(() -> broken.get(4).getExecutable().execute()).isInstanceOf(TestAbortedException.class)
                .hasMessageContaining("not covered by broken");
        assertThat(sink).extracting(ScenarioResult::verdict).containsExactly(Verdict.PASS, Verdict.FAIL, Verdict.NOT_COVERED);
    }

    private static com.legacytonew.bugzooky.parity.scenario.Expectation<Object> landedOnNothing() {
        return new com.legacytonew.bugzooky.parity.scenario.Expectation<>("never reached", (o, c) -> { });
    }

    /** W6.S10, ADR-017: what doesn't apply to a driver's column isn't run there, and counts against nothing. */
    @Test
    void aScenarioThatDoesNotApplyToTheDriversColumnIsNotRun() {
        DriverFactory api = inColumn(FakeBugzooky.correct(), "API", true);
        Scenario<?> typedPercent = scenario("BHV-024", "Typed percent").given(goldenSeed())
                .when(c -> c.identity().login("not", "run")).then(landedOn(Screen.BUG_FORM));
        Scenario<?> spaOnly = scenario("BHV-006", "SPA only").onlyIn("SPA").given(goldenSeed())
                .when(c -> c.identity().login("scooby", "scooby")).then(landedOn(Screen.BUG_LIST));
        Scenario<?> replaced = scenario("BHV-022", "Replaced").exceptIn("API", "DEV-007").given(goldenSeed())
                .when(c -> c.identity().login("scooby", "scooby")).then(landedOn(Screen.BUG_LIST));

        assertThat(List.of(typedPercent, spaOnly, replaced)).map(s -> ParityRunner.run(s, api))
                .extracting(ScenarioResult::verdict, ScenarioResult::detail).containsExactly(
                        org.assertj.core.groups.Tuple.tuple(Verdict.NOT_APPLICABLE, "BHV-024 is \u2796 in the matrix's API column"),
                        org.assertj.core.groups.Tuple.tuple(Verdict.NOT_APPLICABLE, "written for the SPA column only"),
                        org.assertj.core.groups.Tuple.tuple(Verdict.NOT_APPLICABLE, "replaced in the API column by DEV-007"));
        assertThat(ParityRunner.run(spaOnly, inColumn(FakeBugzooky.correct(), "SPA", true)).verdict()).isEqualTo(Verdict.PASS);
        assertThat(ParityRunner.run(replaced, FakeBugzooky.correct()).verdict()).as("a driver in no column").isEqualTo(Verdict.PASS);
        assertThatThrownBy(() -> ParityRunner.dynamicTests(List.of(typedPercent), List.of(api), r -> { }).forEach(ParityRunnerTest::execute))
                .isInstanceOf(TestAbortedException.class).hasMessageContaining("not applicable to fake");
    }

    /** ADR-017: a driver that words its own refusals is held to which fields are refused, not to the words. */
    @Test
    void aDriverThatWordsItsOwnRefusalsIsCheckedForTheFieldsOnly() {
        Scenario<?> otherWords = scenario("BHV-023", "Other words")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> c.bugs().save(com.legacytonew.bugzooky.parity.driver.BugForm.edit(1).shortDescription("")))
                .then(fieldError(Field.SHORT_DESCRIPTION, "Not the words the fake uses"))
                .and(com.legacytonew.bugzooky.parity.scenario.Expectations.fieldErrorsExactly(
                        new com.legacytonew.bugzooky.parity.driver.FieldError(Field.SHORT_DESCRIPTION, "x"),
                        new com.legacytonew.bugzooky.parity.driver.FieldError(Field.SHORT_DESCRIPTION, "y")))
                .and(com.legacytonew.bugzooky.parity.scenario.Expectations.message("Not shown"));
        Scenario<?> otherField = scenario("BHV-023", "Other field")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> c.bugs().save(com.legacytonew.bugzooky.parity.driver.BugForm.edit(1).shortDescription("")))
                .then(fieldError(Field.LONG_DESCRIPTION, "Long Description is a required field"));

        assertThat(ParityRunner.run(otherWords, FakeBugzooky.correct()).verdict()).isEqualTo(Verdict.FAIL);
        assertThat(ParityRunner.run(otherWords, inColumn(FakeBugzooky.correct(), null, false)).verdict()).isEqualTo(Verdict.PASS);
        assertThat(ParityRunner.run(otherField, inColumn(FakeBugzooky.correct(), null, false)).verdict()).isEqualTo(Verdict.FAIL);
    }

    private static void execute(DynamicNode node) {
        if (node instanceof DynamicContainer container) {
            container.getChildren().forEach(ParityRunnerTest::execute);
        } else {
            try {
                ((DynamicTest) node).getExecutable().execute();
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Throwable t) {
                throw new IllegalStateException(t);
            }
        }
    }

    private static DriverFactory inColumn(DriverFactory fake, String column, boolean presentation) {
        return new DriverFactory() {
            @Override public String name() { return fake.name(); }
            @Override public String matrixColumn() { return column; }
            @Override public boolean checksPresentation() { return presentation; }
            @Override public String description() { return fake.description(); }
            @Override public com.legacytonew.bugzooky.parity.driver.ParityDriver open() { return fake.open(); }
            @Override public void resetToSeed() { fake.resetToSeed(); }
        };
    }

    private List<String> verdicts(DriverFactory driver) {
        Function<ScenarioResult, String> line = r -> r.scenario() + "=" + r.verdict();
        return ParityRunner.runAll(examples, List.of(driver)).stream().map(line).collect(Collectors.toList());
    }
}
