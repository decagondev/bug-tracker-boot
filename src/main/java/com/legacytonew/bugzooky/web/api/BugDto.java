package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.IntStream;

/**
 * One bug as the API shows it (W6.S3). The open date is the moment it was filed; the due date is a day,
 * in the server's time zone, as the form takes it. The percent complete is the stored fraction, from 0 to 1
 * (the form shows and takes it multiplied by 100). The version is the one a change must send back
 * (DEV-036, W6.S4). The updated date is when a save last changed it, and the reporter who filed it, if known
 * (W19.S1, ADR-022). Its labels are in order (W21.S1, ADR-023).
 */
public record BugDto(int id, Integer version, String shortDescription, String longDescription, String status,
        String priority, ComponentDto component, PersonDto owner, Instant openDate, LocalDate dueDate,
        Float percentComplete, List<AttachmentDto> attachments, Instant updatedDate, PersonDto reporter,
        List<String> labels) {

    static BugDto of(Bug bug, ZoneId zone, List<String> labels) {
        return new BugDto(bug.getId(), bug.getVersion(), bug.getShortDescription(), bug.getLongDescription(),
                name(bug.getStatus()), name(bug.getPriority()),
                bug.getComponent() == null ? null : ComponentDto.of(bug.getComponent()),
                bug.getOwner() == null ? null : PersonDto.of(bug.getOwner()),
                bug.getOpenDate() == null ? null : bug.getOpenDate().toInstant(), day(bug, zone),
                bug.getPercentComplete(),
                IntStream.range(0, bug.getAttachments().size())
                        .mapToObj(i -> AttachmentDto.of(i, bug.getAttachments().get(i))).toList(),
                instant(bug.getUpdatedDate()), bug.getReporter() == null ? null : PersonDto.of(bug.getReporter()),
                labels);
    }

    static Instant instant(java.util.Date date) {
        return date == null ? null : date.toInstant();
    }

    static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }

    static LocalDate day(Bug bug, ZoneId zone) {
        return bug.getDueDate() == null ? null : bug.getDueDate().toInstant().atZone(zone).toLocalDate();
    }
}
