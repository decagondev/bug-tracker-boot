package com.legacytonew.bugzooky.parity.driver;

import java.time.LocalDate;
import java.util.Optional;

/**
 * One row of the bug list. Names, not ids, for component and owner: that's what the user sees. Text
 * is as stored, with whitespace kept (HTML would collapse "  " on screen; drivers must not).
 * {@code openedOn} is empty for a bug with no open date (bulk-added, BHV-036); status may be "".
 */
public record BugRow(int id, Optional<LocalDate> openedOn, String shortDescription, String component, String priority,
                     String status, String owner) { }
