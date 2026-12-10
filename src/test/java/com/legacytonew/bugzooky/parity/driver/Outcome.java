package com.legacytonew.bugzooky.parity.driver;

import java.util.List;
import java.util.Optional;

/**
 * What a user sees after an action:
 *
 * @param screen where they end up (after redirects)
 * @param fieldErrors validation messages tied to a field
 * @param messages other messages: errors that name no field, and confirmations
 * @param inputs the fields the screen asks for (empty when it asks for none)
 * @param signedInAs the name the screen shows for the signed-in user ("Scooby Doo"), if any
 * @param bugId the bug the screen shows (on the bug form), if any
 */
public record Outcome(Screen screen, List<FieldError> fieldErrors, List<String> messages, List<Field> inputs,
                      Optional<String> signedInAs, Optional<Integer> bugId) {

    public Outcome {
        fieldErrors = List.copyOf(fieldErrors);
        messages = List.copyOf(messages);
        inputs = List.copyOf(inputs);
    }

    public Outcome(Screen screen, List<FieldError> fieldErrors, List<String> messages) {
        this(screen, fieldErrors, messages, List.of(), Optional.empty(), Optional.empty());
    }

    public static Outcome on(Screen screen) {
        return new Outcome(screen, List.of(), List.of());
    }

    public boolean hasErrors() {
        return !fieldErrors.isEmpty();
    }
}
