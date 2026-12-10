package com.legacytonew.bugzooky.parity.driver;

import java.util.List;

/**
 * What a user sees after an action: the screen they end up on (after redirects), the field errors
 * shown, and any other messages (global errors, confirmations).
 */
public record Outcome(Screen screen, List<FieldError> fieldErrors, List<String> messages) {

    public Outcome {
        fieldErrors = List.copyOf(fieldErrors);
        messages = List.copyOf(messages);
    }

    public static Outcome on(Screen screen) {
        return new Outcome(screen, List.of(), List.of());
    }

    public boolean hasErrors() {
        return !fieldErrors.isEmpty();
    }
}
