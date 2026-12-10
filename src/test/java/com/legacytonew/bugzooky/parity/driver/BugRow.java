package com.legacytonew.bugzooky.parity.driver;

import java.time.LocalDate;

/**
 * One row of the bug list. Names, not ids, for component and owner: that's what the user sees. Text
 * is as stored, with whitespace kept (HTML would collapse "  " on screen; drivers must not).
 */
public record BugRow(int id, LocalDate openedOn, String shortDescription, String component, String priority,
                     String status, String owner) { }
