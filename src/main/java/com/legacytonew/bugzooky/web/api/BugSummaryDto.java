package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * A bug as the API's list shows it (W6.S3): everything but the long text, the attachments and the reporter.
 * It says when the bug was last changed (W19.S1).
 */
public record BugSummaryDto(int id, String shortDescription, String status, String priority, ComponentDto component,
        PersonDto owner, Instant openDate, LocalDate dueDate, Float percentComplete,
        Instant updatedDate) {

    static BugSummaryDto of(Bug bug, ZoneId zone) {
        return new BugSummaryDto(bug.getId(), bug.getShortDescription(), BugDto.name(bug.getStatus()),
                BugDto.name(bug.getPriority()), bug.getComponent() == null ? null : ComponentDto.of(bug.getComponent()),
                bug.getOwner() == null ? null : PersonDto.of(bug.getOwner()),
                bug.getOpenDate() == null ? null : bug.getOpenDate().toInstant(), BugDto.day(bug, zone),
                bug.getPercentComplete(), BugDto.instant(bug.getUpdatedDate()));
    }
}
