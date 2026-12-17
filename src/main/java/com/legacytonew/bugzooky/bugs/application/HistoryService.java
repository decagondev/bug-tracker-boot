package com.legacytonew.bugzooky.bugs.application;

import com.legacytonew.bugzooky.bugs.application.port.HistoryStore;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.BugChange;
import com.legacytonew.bugzooky.bugs.domain.FieldChange;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * A bug's history (W19.S5, ADR-022): each save that changes a bug's fields, or adds a file to it, recorded with
 * who saved it and when. A field's values are kept as the form shows them: the component by name, the owner by
 * username, the due date as its day, the percent complete as a whole percent.
 */
@Service
public class HistoryService {

    private final HistoryStore history;
    private final Clock clock;

    private org.springframework.context.ApplicationEventPublisher events = event -> { };

    public HistoryService(HistoryStore history, Clock clock) {
        this.history = history;
        this.clock = clock;
    }

    /** Where a recorded change is told (W22.S2), so the bug's watchers hear of it; nowhere until set. */
    @org.springframework.beans.factory.annotation.Autowired
    public void setEvents(org.springframework.context.ApplicationEventPublisher events) {
        this.events = events;
    }

    public List<BugChange> of(int bugId) {
        return history.of(bugId);
    }

    /** The bug's fields as the history shows them, in the form's order, by their API names. */
    public Map<String, String> shown(Bug bug) {
        Map<String, String> shown = new LinkedHashMap<>();
        shown.put("shortDescription", bug.getShortDescription());
        shown.put("longDescription", bug.getLongDescription());
        shown.put("status", bug.getStatus() == null ? null : bug.getStatus().name());
        shown.put("priority", bug.getPriority() == null ? null : bug.getPriority().name());
        shown.put("component", bug.getComponent() == null ? null : bug.getComponent().getName());
        shown.put("owner", bug.getOwner() == null ? null : bug.getOwner().getUsername());
        shown.put("dueDate", bug.getDueDate() == null ? null
                : bug.getDueDate().toInstant().atZone(clock.getZone()).toLocalDate().toString());
        shown.put("percentComplete", bug.getPercentComplete() == null ? null
                : Math.round(bug.getPercentComplete() * 100) + "%");
        return shown;
    }

    /** Records the fields a save changed, from what they were before it; nothing when it changed none. */
    public void recordSave(int bugId, Map<String, String> before, Map<String, String> after, Person author) {
        List<FieldChange> changed = new ArrayList<>();
        after.forEach((field, to) -> {
            String from = before.get(field);
            if (!Objects.equals(from, to)) {
                changed.add(new FieldChange(field, from, to));
            }
        });
        if (!changed.isEmpty()) {
            add(bugId, author, changed);
        }
    }

    /** Records a file added to the bug. */
    public void recordAttachment(int bugId, String name, Person author) {
        add(bugId, author, List.of(new FieldChange("attachment", null, name)));
    }

    private void add(int bugId, Person author, List<FieldChange> changed) {
        history.add(bugId, author, now(), changed);
        events.publishEvent(new BugActivity(bugId, BugActivity.CHANGE, author));
    }

    private java.time.Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }
}
