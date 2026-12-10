package com.legacytonew.bugzooky.parity.scenario;

/** The step under test; returns what the user observed (an {@code Outcome}, rows, a download...). */
@FunctionalInterface
public interface Action<O> {

    O perform(ScenarioContext context);
}
