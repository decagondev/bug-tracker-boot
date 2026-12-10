package com.legacytonew.bugzooky.parity.runner;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.driver.NotCovered;
import com.legacytonew.bugzooky.parity.driver.ParityDriver;
import com.legacytonew.bugzooky.parity.scenario.Expectation;
import com.legacytonew.bugzooky.parity.scenario.Given;
import com.legacytonew.bugzooky.parity.scenario.Scenario;
import com.legacytonew.bugzooky.parity.scenario.ScenarioContext;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.DynamicTest;
import org.opentest4j.TestAbortedException;

/**
 * Runs scenarios against drivers. Each run gets a new driver session; the givens set it up, the
 * action observes, and every expectation is checked (all of them, so one run reports every
 * difference, not just the first).
 */
public final class ParityRunner {

    private ParityRunner() {
    }

    public static ScenarioResult run(Scenario<?> scenario, DriverFactory factory) {
        long start = System.nanoTime();
        Verdict verdict;
        String detail = null;
        try (ParityDriver driver = factory.open()) {
            List<String> failures = execute(scenario, new ScenarioContext(factory, driver));
            verdict = failures.isEmpty() ? Verdict.PASS : Verdict.FAIL;
            detail = failures.isEmpty() ? null : String.join("\n", failures);
        } catch (NotCovered e) {
            verdict = Verdict.NOT_COVERED;
            detail = e.getMessage();
        } catch (AssertionError e) {
            verdict = Verdict.FAIL;
            detail = firstLines(e.getMessage());
        } catch (Exception | LinkageError e) {
            verdict = Verdict.FAIL;
            detail = "error: " + e + (e.getCause() == null ? "" : " (cause: " + e.getCause() + ")");
        }
        return new ScenarioResult(scenario.name(), scenario.behaviours(), factory.name(), verdict, detail,
                scenario.knownLegacyDefect().orElse(null), scenario.deviation().orElse(null),
                (System.nanoTime() - start) / 1_000_000);
    }

    public static List<ScenarioResult> runAll(List<Scenario<?>> scenarios, List<DriverFactory> drivers) {
        List<ScenarioResult> results = new ArrayList<>();
        for (DriverFactory driver : drivers) {
            for (Scenario<?> scenario : scenarios) {
                results.add(run(scenario, driver));
            }
        }
        return results;
    }

    /**
     * One JUnit container per driver, one test per scenario. A failure fails the test; not covered
     * shows as skipped. Every result also goes to {@code sink}, for the scorecard.
     */
    public static Stream<DynamicNode> dynamicTests(List<Scenario<?>> scenarios, List<DriverFactory> drivers,
                                                   Consumer<ScenarioResult> sink) {
        return drivers.stream().map(driver -> DynamicContainer.dynamicContainer(driver.name() + ": " + driver.description(),
                scenarios.stream().map(scenario -> DynamicTest.dynamicTest(scenario.name(), () -> {
                    ScenarioResult result = run(scenario, driver);
                    sink.accept(result);
                    asJUnitOutcome(result);
                }))));
    }

    /** Throws what JUnit expects for the verdict: nothing, a failure, or an abort (shown as skipped). */
    static void asJUnitOutcome(ScenarioResult result) {
        switch (result.verdict()) {
            case PASS:
                return;
            case NOT_COVERED:
                throw new TestAbortedException("not covered by " + result.driver() + ": " + result.detail());
            default:
                Assertions.fail(result.scenario() + " [" + result.driver() + "]\n" + result.detail());
        }
    }

    private static <O> List<String> execute(Scenario<O> scenario, ScenarioContext context) {
        for (Given given : scenario.givens()) {
            given.step().accept(context);
        }
        O observed = scenario.action().perform(context);
        List<String> failures = new ArrayList<>();
        for (Expectation<? super O> expectation : scenario.expectations()) {
            try {
                check(expectation, observed, context);
            } catch (AssertionError e) {
                failures.add("expected: " + expectation.description() + "\n  " + firstLines(e.getMessage()).replace("\n", "\n  "));
            }
        }
        return failures;
    }

    private static <O> void check(Expectation<O> expectation, Object observed, ScenarioContext context) {
        @SuppressWarnings("unchecked")
        O typed = (O) observed;
        expectation.check().accept(typed, context);
    }

    private static String firstLines(String message) {
        if (message == null) {
            return "(no message)";
        }
        String trimmed = message.strip();
        String[] lines = trimmed.split("\\R");
        return lines.length <= 12 ? trimmed : String.join("\n", List.of(lines).subList(0, 12)) + "\n...";
    }
}
