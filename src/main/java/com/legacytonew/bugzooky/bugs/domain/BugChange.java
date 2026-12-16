package com.legacytonew.bugzooky.bugs.domain;

import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Instant;
import java.util.List;

/** A save that changed a bug (W19.S5, ADR-022): who saved it, when, and each field it changed, in order. */
public record BugChange(int id, int bugId, Person author, Instant changedDate, List<FieldChange> changes) {

    public BugChange {
        changes = List.copyOf(changes);
    }
}
