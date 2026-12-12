package com.legacytonew.bugzooky.web.mvc.register;

import java.util.Optional;

/**
 * The single-field checks of the registration form, with Stripes' messages: required, then at least and at
 * most so many characters, on the value trimmed, as Stripes checked it (BHV-009, BHV-011).
 */
final class RegistrationChecks {

    private RegistrationChecks() {
    }

    /** The value trimmed; null when nothing is left. */
    static String trimmed(String value) {
        String trimmed = value == null ? null : value.trim();
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }

    /** The field's error, if it has one: {@code min} 0 means no minimum. */
    static Optional<String> check(String value, String label, int min, int max) {
        String trimmed = trimmed(value);
        if (trimmed == null) {
            return Optional.of(label + " is a required field");
        }
        if (trimmed.length() < min) {
            return Optional.of(label + " must be at least " + min + " characters long");
        }
        if (trimmed.length() > max) {
            return Optional.of(label + " must be no more than " + max + " characters long");
        }
        return Optional.empty();
    }
}
