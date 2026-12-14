package com.legacytonew.bugzooky.smoke;

import java.util.Map;

/**
 * The account the smoke checks log in with (W9.S7). A local or throwaway instance has the seed user
 * {@code scooby}; production has no seed, so the scheduled run names a monitoring account in the
 * environment: {@code SMOKE_USERNAME} and {@code SMOKE_PASSWORD}. In the environment and not on the
 * command line, where every user of the machine could read it.
 */
public record SmokeAccount(String username, String password) {

    /** The seed user every local and throwaway instance has. */
    static final SmokeAccount SEED = new SmokeAccount("scooby", "scooby");

    /** The account {@code environment} names, or the seed user if it names none (or names it blank). */
    static SmokeAccount from(Map<String, String> environment) {
        String username = environment.getOrDefault("SMOKE_USERNAME", "").strip();
        String password = environment.getOrDefault("SMOKE_PASSWORD", "").strip();
        return username.isEmpty() || password.isEmpty() ? SEED : new SmokeAccount(username, password);
    }

    /** Without the password: this is what a failed assertion would print. */
    @Override
    public String toString() {
        return "SmokeAccount[" + username + "]";
    }
}
