package com.legacytonew.bugzooky.parity.scenario;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * One checked behaviour, written once and run against every driver (ADR-008):
 *
 * <pre>{@code
 * scenario("BHV-024", "Percent complete above 100% is rejected")
 *     .given(goldenSeed(), loggedInAs("scooby"))
 *     .when(c -> c.bugs().save(BugForm.edit(1).percentComplete("150%")))
 *     .then(fieldError(Field.PERCENT_COMPLETE, "..."))
 *     .and(bugUnchanged(1));
 * }</pre>
 *
 * Immutable: every builder step returns a new object.
 *
 * @param <O> what the action observes
 */
public final class Scenario<O> {

    private static final Pattern BEHAVIOUR_ID = Pattern.compile("BHV-\\d{3}");

    private final List<String> behaviours;
    private final String title;
    private final String knownLegacyDefect;
    private final String deviation;
    private final Columns columns;
    private final List<Given> givens;
    private final Action<O> action;
    private final List<Expectation<? super O>> expectations;

    private Scenario(List<String> behaviours, String title, String knownLegacyDefect, String deviation, Columns columns,
                     List<Given> givens, Action<O> action, List<Expectation<? super O>> expectations) {
        this.behaviours = List.copyOf(behaviours);
        this.title = title;
        this.knownLegacyDefect = knownLegacyDefect;
        this.deviation = deviation;
        this.columns = columns;
        this.givens = List.copyOf(givens);
        this.action = action;
        this.expectations = List.copyOf(expectations);
    }

    /** Starts a scenario for a behaviour from the parity matrix. */
    public static Draft scenario(String behaviourId, String title) {
        return new Draft(List.of(checkId(behaviourId)), Objects.requireNonNull(title), null, null, Columns.EVERY, List.of());
    }

    /** Adds an expectation. */
    public Scenario<O> and(Expectation<? super O> expectation) {
        List<Expectation<? super O>> more = new ArrayList<>(expectations);
        more.add(Objects.requireNonNull(expectation));
        return new Scenario<>(behaviours, title, knownLegacyDefect, deviation, columns, givens, action, more);
    }

    /** The first behaviour is the one the scenario is about; others are also exercised by it. */
    public List<String> behaviours() { return behaviours; }

    public String title() { return title; }

    /** Set when the scenario asserts a legacy defect on purpose, until its deviation slice flips it. */
    public Optional<String> knownLegacyDefect() { return Optional.ofNullable(knownLegacyDefect); }

    /**
     * Set when the scenario asserts the new behaviour of an implemented deviation (e.g. "DEV-001"), so
     * it is expected to differ from {@code baseline/wave-0}.
     */
    public Optional<String> deviation() { return Optional.ofNullable(deviation); }

    /**
     * Whether the scenario runs on a driver filling this parity-matrix column (W6.S10, ADR-017): every
     * scenario does, unless it is written for one column only (an API deviation's own scenario), or a
     * deviation in that column replaces it there.
     *
     * @param column the driver's column (HTML, API, SPA), or null for a driver that fills none
     */
    public boolean runsOn(String column) {
        return (columns.only().isEmpty() || columns.only().contains(column))
                && (column == null || !columns.except().containsKey(column));
    }

    /** The columns this scenario is for, if it is written for some only; empty when it runs in every column. */
    public java.util.Set<String> onlyIn() { return columns.only(); }

    /** The columns where a deviation replaces this scenario, each with that deviation's id. */
    public Map<String, String> exceptIn() { return columns.except(); }

    public List<Given> givens() { return givens; }

    public Action<O> action() { return action; }

    public List<Expectation<? super O>> expectations() { return expectations; }

    /** Unique within the catalogue: "BHV-005 Wrong password is refused". */
    public String name() {
        return behaviours.get(0) + " " + title;
    }

    @Override
    public String toString() {
        return name();
    }

    private static String checkId(String id) {
        if (id == null || !BEHAVIOUR_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Not a behaviour id (BHV-nnn): " + id);
        }
        return id;
    }

    /** Where a scenario runs: every column but those in {@code except}, or only those in {@code only}. */
    private record Columns(java.util.Set<String> only, Map<String, String> except) {
        static final Columns EVERY = new Columns(java.util.Set.of(), Map.of());
    }

    /** A scenario before its action and first expectation. */
    public static final class Draft {

        private final List<String> behaviours;
        private final String title;
        private final String knownLegacyDefect;
        private final String deviation;
        private final Columns columns;
        private final List<Given> givens;

        private Draft(List<String> behaviours, String title, String knownLegacyDefect, String deviation,
                      Columns columns, List<Given> givens) {
            this.behaviours = behaviours;
            this.title = title;
            this.knownLegacyDefect = knownLegacyDefect;
            this.deviation = deviation;
            this.columns = columns;
            this.givens = givens;
        }

        /**
         * Runs only on drivers filling this column (and any other it is also for): the scenario of a deviation
         * made there alone. The React app is the API's client, so one the API makes may be the app's too (W8.S9).
         */
        public Draft onlyIn(String column) {
            if (!columns.except().isEmpty()) {
                throw new IllegalStateException("A scenario is for one column, or for all but some, not both");
            }
            java.util.Set<String> only = new java.util.LinkedHashSet<>(columns.only());
            only.add(Objects.requireNonNull(column));
            return new Draft(behaviours, title, knownLegacyDefect, deviation,
                    new Columns(java.util.Collections.unmodifiableSet(only), Map.of()), givens);
        }

        /** Doesn't run in this column, where the deviation replaces it (its own scenario runs there instead). */
        public Draft exceptIn(String column, String deviationId) {
            if (deviationId == null || !deviationId.matches("DEV-\\d{3}")) {
                throw new IllegalArgumentException("Not a deviation id (DEV-nnn): " + deviationId);
            }
            if (!columns.only().isEmpty()) {
                throw new IllegalStateException("A scenario is for one column, or for all but some, not both");
            }
            Map<String, String> except = new java.util.LinkedHashMap<>(columns.except());
            except.put(Objects.requireNonNull(column), deviationId);
            return new Draft(behaviours, title, knownLegacyDefect, deviation, new Columns(java.util.Set.of(), Map.copyOf(except)), givens);
        }

        /** More behaviours this scenario also checks. */
        public Draft alsoCovers(String... behaviourIds) {
            List<String> more = new ArrayList<>(behaviours);
            Arrays.stream(behaviourIds).map(Scenario::checkId).forEach(more::add);
            return new Draft(more, title, knownLegacyDefect, deviation, columns, givens);
        }

        /** Marks the scenario as asserting a known legacy defect (e.g. "BUG-008"). */
        public Draft knownLegacyDefect(String bugId) {
            if (bugId == null || !bugId.matches("BUG-\\d{3}")) {
                throw new IllegalArgumentException("Not a bug id (BUG-nnn): " + bugId);
            }
            if (deviation != null) {
                throw new IllegalStateException("A scenario asserts a legacy defect or a deviation, not both");
            }
            return new Draft(behaviours, title, bugId, deviation, columns, givens);
        }

        /** Marks the scenario as asserting an implemented deviation's new behaviour (e.g. "DEV-001"). */
        public Draft implementsDeviation(String deviationId) {
            if (deviationId == null || !deviationId.matches("DEV-\\d{3}")) {
                throw new IllegalArgumentException("Not a deviation id (DEV-nnn): " + deviationId);
            }
            if (knownLegacyDefect != null) {
                throw new IllegalStateException("A scenario asserts a legacy defect or a deviation, not both");
            }
            return new Draft(behaviours, title, knownLegacyDefect, deviationId, columns, givens);
        }

        public Draft given(Given... steps) {
            List<Given> more = new ArrayList<>(givens);
            more.addAll(Arrays.asList(steps));
            return new Draft(behaviours, title, knownLegacyDefect, deviation, columns, more);
        }

        public <O> When<O> when(Action<O> action) {
            return new When<>(this, Objects.requireNonNull(action));
        }
    }

    /** A scenario with its action, waiting for the first expectation. */
    public static final class When<O> {

        private final Draft draft;
        private final Action<O> action;

        private When(Draft draft, Action<O> action) {
            this.draft = draft;
            this.action = action;
        }

        public Scenario<O> then(Expectation<? super O> expectation) {
            return new Scenario<>(draft.behaviours, draft.title, draft.knownLegacyDefect, draft.deviation, draft.columns, draft.givens, action,
                    List.of(Objects.requireNonNull(expectation)));
        }
    }
}
