package com.legacytonew.bugzooky.bugs.domain;

import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Instant;

/**
 * A comment on a bug (W19.S3, ADR-022): who wrote it, when, and what. The author is null only if the person
 * is gone from the store entirely, which the app never does (a person is marked deleted, ADR-015).
 */
public record Comment(int id, int bugId, Person author, Instant createdDate, String text) {
}
