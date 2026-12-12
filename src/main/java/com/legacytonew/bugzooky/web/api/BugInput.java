package com.legacytonew.bugzooky.web.api;

import java.time.LocalDate;

/**
 * A bug as a client sends it to {@code POST /api/v1/bugs} or {@code PUT /api/v1/bugs/{id}} (W6.S4). Both
 * descriptions are required; the rest may be left out, which on a change clears them. Statuses and
 * priorities by name, the component and owner by id, the percent complete a fraction from 0 to 1, the due
 * date a day. A change sends the version it read (DEV-036).
 */
public record BugInput(String shortDescription, String longDescription, String status, String priority,
        Integer componentId, Integer ownerId, LocalDate dueDate, Float percentComplete, Integer version) {
}
