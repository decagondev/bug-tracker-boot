package com.legacytonew.bugzooky.parity.scenario;

import java.util.function.BiConsumer;

/**
 * A check on the observation. The check throws {@link AssertionError} (AssertJ is fine) when the
 * behaviour differs; the description is what the scorecard shows.
 */
public record Expectation<O>(String description, BiConsumer<? super O, ScenarioContext> check) {

    @Override
    public String toString() {
        return description;
    }
}
