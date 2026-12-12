package com.legacytonew.bugzooky.web.api;

/**
 * One row of {@code POST /api/v1/bugs/batch} (W6.S5): the Bulk page's five fields, all required, and for a
 * bug being edited its id and the version it read (DEV-036). A row without an id adds a bug.
 */
public record BulkBugInput(Integer id, Integer version, Integer componentId, Integer ownerId, String priority,
        String shortDescription, String longDescription) {
}
