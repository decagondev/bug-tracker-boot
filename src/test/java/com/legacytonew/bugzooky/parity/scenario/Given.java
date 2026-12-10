package com.legacytonew.bugzooky.parity.scenario;

import java.util.function.Consumer;

/** A precondition step, e.g. "golden seed" or "logged in as scooby". */
public record Given(String description, Consumer<ScenarioContext> step) {

    @Override
    public String toString() {
        return description;
    }
}
