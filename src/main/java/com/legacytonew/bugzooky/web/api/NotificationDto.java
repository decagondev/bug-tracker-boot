package com.legacytonew.bugzooky.web.api;

import java.time.Instant;

/** A notification (W22.S2): what was done (change or comment), to which bug, by whom, when, and if read. */
public record NotificationDto(int id, String kind, NotifiedBugDto bug, PersonDto actor, Instant createdDate,
        boolean read) {

    /** The bug a notification is about: enough to show and open it. */
    public record NotifiedBugDto(int id, String shortDescription) {
    }
}
