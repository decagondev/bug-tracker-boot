package com.legacytonew.bugzooky.bugs.domain;

import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Instant;

/**
 * A comment on a bug (W19.S3, ADR-022): who wrote it, when, and what. The author is null only if the person
 * is gone from the store entirely, which the app never does (a person is marked deleted, ADR-015). Its author may change
 * its text, which marks when ({@code editedDate}, W20.S3), or delete it.
 */
public record Comment(int id, int bugId, Person author, Instant createdDate, String text, Instant editedDate) {

    /** A comment never edited. */
    public Comment(int id, int bugId, Person author, Instant createdDate, String text) {
        this(id, bugId, author, createdDate, text, null);
    }

    /** Whether this person wrote it (W20.S3): only they may change or delete it. */
    public boolean writtenBy(Person person) {
        return author != null && person != null && author.getId() != null && author.getId().equals(person.getId());
    }
}
