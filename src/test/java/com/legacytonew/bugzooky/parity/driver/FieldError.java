package com.legacytonew.bugzooky.parity.driver;

/** A validation message attached to a field, exactly as the user reads it. */
public record FieldError(Field field, String message) { }
