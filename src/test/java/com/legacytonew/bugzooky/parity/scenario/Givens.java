package com.legacytonew.bugzooky.parity.scenario;

import com.legacytonew.bugzooky.parity.driver.Outcome;
import com.legacytonew.bugzooky.parity.driver.Screen;

/** The standard preconditions. */
public final class Givens {

    private Givens() {
    }

    /** The implementation's data is exactly the golden seed. */
    public static Given goldenSeed() {
        return new Given("golden seed", ScenarioContext::resetToSeed);
    }

    /** Logged in through the login screen as a seed user (whose password is their username). */
    public static Given loggedInAs(String username) {
        return new Given("logged in as " + username, c -> {
            Outcome outcome = c.identity().login(username, c.seed().person(username).password());
            if (outcome.screen() != Screen.BUG_LIST) {
                throw new AssertionError("Given 'logged in as " + username + "' failed: " + outcome);
            }
        });
    }
}
