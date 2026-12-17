package com.legacytonew.bugzooky.bugs.domain;

import java.time.Instant;

/**
 * Something done to a bug, for one person who watches it (W22.S2, ADR-024): what (a change or a comment), by
 * whom, when, and whether they have read it.
 */
public record Notification(int id, int personId, int bugId, String kind, Integer actorId, Instant createdDate,
        boolean read) {
}
