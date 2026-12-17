package com.legacytonew.bugzooky.web.api;

/**
 * The body of {@code POST /api/v1/bugs/{id}/links} (W21.S4): the link's kind as this bug sees it
 * (duplicateOf, duplicatedBy, blocks, blockedBy or relatedTo) and the other bug.
 */
public record LinkInput(String kind, Integer bugId) {
}
