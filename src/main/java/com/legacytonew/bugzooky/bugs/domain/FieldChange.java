package com.legacytonew.bugzooky.bugs.domain;

/** One field a save changed (W19.S5): its API name, and its value before and after as the form shows it. */
public record FieldChange(String field, String from, String to) {
}
