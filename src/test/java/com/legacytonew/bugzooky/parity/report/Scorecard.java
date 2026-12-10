package com.legacytonew.bugzooky.parity.report;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.runner.ScenarioResult;
import com.legacytonew.bugzooky.parity.runner.Verdict;
import com.legacytonew.bugzooky.parity.scenario.Scenario;

/**
 * Every behaviour × driver, summed up per driver (quality-strategy §4.4):
 *
 * <pre>
 * Parity score (driver) = passed / (behaviours − approved deviations − not covered − not applicable)
 * Coverage (driver)     = scenarios the driver ran / scenarios in the catalogue
 * </pre>
 *
 * A behaviour's cell is ➖ if the matrix marks it not applicable to the driver's column, ⚖️ if a
 * deviation for it is approved but not yet implemented, ❌ if any of its scenarios failed on that
 * driver, ✅ if all that ran passed, and ⬜ if none ran. ➖ and ⚖️ aren't scored.
 */
public record Scorecard(String generatedAt, List<DriverInfo> drivers, List<DriverSummary> summaries,
                        List<BehaviourRow> behaviours, List<ScenarioResult> scenarios, List<String> problems) {

    public record DriverInfo(String name, String description) { }

    /** @param score null when nothing is scorable yet */
    public record DriverSummary(String driver, int behaviours, int passed, int failed, int deviations, int notCovered,
                                int notApplicable, Double score, int scenariosRun, int scenariosTotal) { }

    public record BehaviourRow(String id, String area, String description, String policy, Map<String, Cell> cells,
                               List<String> scenarios) { }

    public static Scorecard build(BehaviourInventory inventory, List<DriverFactory> drivers, List<Scenario<?>> catalogue,
                                  List<ScenarioResult> results, Clock clock) {
        List<String> names = drivers.stream().map(DriverFactory::name).collect(Collectors.toList());
        Map<String, String> columns = new LinkedHashMap<>();
        drivers.forEach(d -> columns.put(d.name(), d.matrixColumn()));
        List<BehaviourRow> rows = new ArrayList<>();
        for (BehaviourInventory.Behaviour b : inventory.behaviours()) {
            Map<String, Cell> cells = new LinkedHashMap<>();
            boolean inFlux = !inventory.inFluxDeviations(b.id()).isEmpty();
            for (String driver : names) {
                cells.put(driver, !b.appliesTo(columns.get(driver)) ? Cell.NOT_APPLICABLE
                        : inFlux ? Cell.DEVIATION : cell(b.id(), driver, results));
            }
            List<String> scenarioNames = catalogue.stream().filter(s -> s.behaviours().contains(b.id()))
                    .map(Scenario::name).collect(Collectors.toList());
            rows.add(new BehaviourRow(b.id(), b.area(), b.description(), b.policy(), cells, scenarioNames));
        }

        List<DriverSummary> summaries = new ArrayList<>();
        for (String driver : names) {
            int passed = count(rows, driver, Cell.PASS);
            int failed = count(rows, driver, Cell.FAIL);
            int deviations = count(rows, driver, Cell.DEVIATION);
            int notCovered = count(rows, driver, Cell.NOT_COVERED);
            int notApplicable = count(rows, driver, Cell.NOT_APPLICABLE);
            int scorable = rows.size() - deviations - notCovered - notApplicable;
            int run = (int) results.stream().filter(r -> r.driver().equals(driver) && r.verdict() != Verdict.NOT_COVERED).count();
            summaries.add(new DriverSummary(driver, rows.size(), passed, failed, deviations, notCovered, notApplicable,
                    scorable == 0 ? null : (double) passed / scorable, run, catalogue.size()));
        }

        List<DriverInfo> info = drivers.stream().map(d -> new DriverInfo(d.name(), d.description())).collect(Collectors.toList());
        return new Scorecard(Instant.now(clock).truncatedTo(ChronoUnit.SECONDS).toString(), info, summaries, rows,
                List.copyOf(results), problems(inventory, catalogue));
    }

    /** Catalogue mistakes: unknown behaviour ids and duplicate scenario names. Should be empty. */
    public static List<String> problems(BehaviourInventory inventory, List<Scenario<?>> catalogue) {
        List<String> problems = new ArrayList<>();
        Set<String> seen = new TreeSet<>();
        for (Scenario<?> s : catalogue) {
            for (String id : s.behaviours()) {
                if (inventory.behaviour(id).isEmpty()) {
                    problems.add("Scenario '" + s.name() + "' cites " + id + ", which isn't in the parity matrix");
                }
            }
            if (!seen.add(s.name())) {
                problems.add("Duplicate scenario name '" + s.name() + "'");
            }
            s.deviation().ifPresent(dev -> {
                var d = inventory.deviations().stream().filter(x -> x.id().equals(dev)).findFirst();
                if (d.isEmpty()) {
                    problems.add("Scenario '" + s.name() + "' implements " + dev + ", which isn't in the deviation ledger");
                } else if (!"Implemented".equalsIgnoreCase(d.get().status())) {
                    problems.add("Scenario '" + s.name() + "' implements " + dev + ", which is " + d.get().status()
                            + ", not Implemented");
                } else if (!d.get().behaviours().contains(s.behaviours().get(0))) {
                    problems.add("Scenario '" + s.name() + "' implements " + dev + ", which doesn't list "
                            + s.behaviours().get(0));
                }
            });
        }
        return problems;
    }

    /** Implemented deviations that no scenario in the (complete) catalogue asserts. */
    public static List<String> unassertedDeviations(BehaviourInventory inventory, List<Scenario<?>> catalogue) {
        return inventory.deviations().stream().filter(d -> "Implemented".equalsIgnoreCase(d.status()))
                .filter(d -> catalogue.stream().noneMatch(s -> s.deviation().filter(d.id()::equals).isPresent()))
                .map(d -> d.id() + " is Implemented but no scenario asserts it").collect(Collectors.toList());
    }

    private static Cell cell(String behaviour, String driver, List<ScenarioResult> results) {
        List<Verdict> verdicts = results.stream()
                .filter(r -> r.driver().equals(driver) && r.behaviours().contains(behaviour))
                .map(ScenarioResult::verdict).filter(v -> v != Verdict.NOT_COVERED)
                .collect(Collectors.toList());
        if (verdicts.isEmpty()) {
            return Cell.NOT_COVERED;
        }
        return verdicts.contains(Verdict.FAIL) ? Cell.FAIL : Cell.PASS;
    }

    private static int count(List<BehaviourRow> rows, String driver, Cell cell) {
        return (int) rows.stream().filter(r -> r.cells().get(driver) == cell).count();
    }
}
