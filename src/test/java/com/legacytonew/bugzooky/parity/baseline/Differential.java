package com.legacytonew.bugzooky.parity.baseline;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import com.legacytonew.bugzooky.parity.runner.ScenarioResult;
import com.legacytonew.bugzooky.parity.runner.Verdict;

/**
 * Sorts the results of running every scenario against the original app (GR-16's differential run).
 * The scenarios describe the current app, so on the original:
 * <ul>
 *   <li>one that asserts an implemented deviation is <em>expected</em> to differ;</li>
 *   <li>one listed as a baseline gap (the original can't do what it needs, with the reason) may differ;
 *       if it matches after all, the list is out of date;</li>
 *   <li>every other one, including those that assert a legacy defect as-is, must match.</li>
 * </ul>
 */
public final class Differential {

    public enum Kind { MATCH, DEVIATION, KNOWN_GAP, NOT_COVERED, NOT_APPLICABLE, UNEXPLAINED, STALE_GAP }

    public record Row(ScenarioResult result, Kind kind, String why) {
    }

    private final List<Row> rows;

    private Differential(List<Row> rows) {
        this.rows = List.copyOf(rows);
    }

    /** @param knownGaps scenario name to the reason the original can't pass it */
    public static Differential of(List<ScenarioResult> results, Map<String, String> knownGaps) {
        List<Row> rows = new ArrayList<>();
        for (ScenarioResult r : results) {
            String gap = knownGaps.get(r.scenario());
            Kind kind;
            String why = null;
            if (r.verdict() == Verdict.NOT_COVERED) {
                kind = Kind.NOT_COVERED;
                why = r.detail();
            } else if (r.verdict() == Verdict.NOT_APPLICABLE) { // another column's scenario (W6.S10)
                kind = Kind.NOT_APPLICABLE;
                why = r.detail();
            } else if (r.verdict() == Verdict.PASS) {
                kind = gap != null ? Kind.STALE_GAP : Kind.MATCH;
                why = gap != null ? "listed as a gap (" + gap + ") but matches the original" : null;
            } else if (r.deviation() != null) {
                kind = Kind.DEVIATION;
                why = r.deviation();
            } else if (gap != null) {
                kind = Kind.KNOWN_GAP;
                why = gap;
            } else {
                kind = Kind.UNEXPLAINED;
                why = r.detail();
            }
            rows.add(new Row(r, kind, why));
        }
        return new Differential(rows);
    }

    public List<Row> rows() {
        return rows;
    }

    public long count(Kind kind) {
        return rows.stream().filter(r -> r.kind() == kind).count();
    }

    /** Unexplained differences and out-of-date gaps: what fails the run. */
    public List<Row> problems() {
        return rows.stream().filter(r -> r.kind() == Kind.UNEXPLAINED || r.kind() == Kind.STALE_GAP).toList();
    }

    /** Gaps listed for scenarios that didn't run (renamed or removed). */
    public Set<String> unusedGaps(Map<String, String> knownGaps) {
        Set<String> unused = new TreeSet<>(knownGaps.keySet());
        rows.forEach(r -> unused.remove(r.result().scenario()));
        return unused;
    }

    public String markdown(String target) {
        StringBuilder md = new StringBuilder("# Differential run against the original app\n\n")
                .append("Target: ").append(target).append("\n\n")
                .append("| Result | Scenarios |\n|---|---|\n");
        for (Kind kind : Kind.values()) {
            md.append("| ").append(kind).append(" | ").append(count(kind)).append(" |\n");
        }
        md.append("\n| Scenario | Result | Why |\n|---|---|---|\n");
        for (Row row : rows) {
            if (row.kind() != Kind.MATCH) {
                String why = row.why() == null ? "" : row.why().lines().findFirst().orElse("").replace("|", "\\|");
                md.append("| ").append(row.result().scenario()).append(" | ").append(row.kind()).append(" | ")
                        .append(why).append(" |\n");
            }
        }
        return md.toString();
    }
}
