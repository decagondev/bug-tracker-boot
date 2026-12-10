package com.legacytonew.bugzooky.parity.scenario;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
    private final List<Given> givens;
    private final Action<O> action;
    private final List<Expectation<? super O>> expectations;

    private Scenario(List<String> behaviours, String title, String knownLegacyDefect, String deviation,
                     List<Given> givens, Action<O> action, List<Expectation<? super O>> expectations) {
        this.behaviours = List.copyOf(behaviours);
        this.title = title;
        this.knownLegacyDefect = knownLegacyDefect;
        this.deviation = deviation;
        this.givens = List.copyOf(givens);
        this.action = action;
        this.expectations = List.copyOf(expectations);
    }

    /** Starts a scenario for a behaviour from the parity matrix. */
    public static Draft scenario(String behaviourId, String title) {
        return new Draft(List.of(checkId(behaviourId)), Objects.requireNonNull(title), null, null, List.of());
    }

    /** Adds an expectation. */
    public Scenario<O> and(Expectation<? super O> expectation) {
        List<Expectation<? super O>> more = new ArrayList<>(expectations);
        more.add(Objects.requireNonNull(expectation));
        return new Scenario<>(behaviours, title, knownLegacyDefect, deviation, givens, action, more);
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

    /** A scenario before its action and first expectation. */
    public static final class Draft {

        private final List<String> behaviours;
        private final String title;
        private final String knownLegacyDefect;
        private final String deviation;
        private final List<Given> givens;

        private Draft(List<String> behaviours, String title, String knownLegacyDefect, String deviation,
                      List<Given> givens) {
            this.behaviours = behaviours;
            this.title = title;
            this.knownLegacyDefect = knownLegacyDefect;
            this.deviation = deviation;
            this.givens = givens;
        }

        /** More behaviours this scenario also checks. */
        public Draft alsoCovers(String... behaviourIds) {
            List<String> more = new ArrayList<>(behaviours);
            Arrays.stream(behaviourIds).map(Scenario::checkId).forEach(more::add);
            return new Draft(more, title, knownLegacyDefect, deviation, givens);
        }

        /** Marks the scenario as asserting a known legacy defect (e.g. "BUG-008"). */
        public Draft knownLegacyDefect(String bugId) {
            if (bugId == null || !bugId.matches("BUG-\\d{3}")) {
                throw new IllegalArgumentException("Not a bug id (BUG-nnn): " + bugId);
            }
            if (deviation != null) {
                throw new IllegalStateException("A scenario asserts a legacy defect or a deviation, not both");
            }
            return new Draft(behaviours, title, bugId, deviation, givens);
        }

        /** Marks the scenario as asserting an implemented deviation's new behaviour (e.g. "DEV-001"). */
        public Draft implementsDeviation(String deviationId) {
            if (deviationId == null || !deviationId.matches("DEV-\\d{3}")) {
                throw new IllegalArgumentException("Not a deviation id (DEV-nnn): " + deviationId);
            }
            if (knownLegacyDefect != null) {
                throw new IllegalStateException("A scenario asserts a legacy defect or a deviation, not both");
            }
            return new Draft(behaviours, title, knownLegacyDefect, deviationId, givens);
        }

        public Draft given(Given... steps) {
            List<Given> more = new ArrayList<>(givens);
            more.addAll(Arrays.asList(steps));
            return new Draft(behaviours, title, knownLegacyDefect, deviation, more);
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
            return new Scenario<>(draft.behaviours, draft.title, draft.knownLegacyDefect, draft.deviation, draft.givens, action,
                    List.of(Objects.requireNonNull(expectation)));
        }
    }
}
