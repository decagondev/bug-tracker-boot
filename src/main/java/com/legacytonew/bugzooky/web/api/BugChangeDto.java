package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.domain.BugChange;
import java.time.Instant;
import java.util.List;

/** A save that changed a bug, as the API shows it (W19.S5): who, when, and each field from what to what. */
public record BugChangeDto(int id, PersonDto author, Instant changedDate, List<FieldChangeDto> changes) {

    /** One field a save changed: its name and its value before and after, as the form shows them. */
    public record FieldChangeDto(String field, String from, String to) {
    }

    static BugChangeDto of(BugChange change) {
        return new BugChangeDto(change.id(), change.author() == null ? null : PersonDto.of(change.author()),
                change.changedDate(),
                change.changes().stream().map(f -> new FieldChangeDto(f.field(), f.from(), f.to())).toList());
    }
}
