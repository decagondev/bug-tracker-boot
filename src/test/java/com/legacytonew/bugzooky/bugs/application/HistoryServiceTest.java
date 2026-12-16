package com.legacytonew.bugzooky.bugs.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.adapter.InMemoryHistoryStore;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.BugChange;
import com.legacytonew.bugzooky.bugs.domain.FieldChange;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** W19.S5: what a bug's history shows of it, and what a save records. */
class HistoryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T09:00:00.123456Z");
    private final InMemoryHistoryStore store = new InMemoryHistoryStore();
    private final HistoryService history = new HistoryService(store, Clock.fixed(NOW, ZoneId.of("Europe/London")));
    private final Person velma = new Person("velma", "pw", "Velma", "Dinkly", "v@example.test");

    private Bug everyField() {
        Bug bug = new Bug();
        bug.setShortDescription("Short");
        bug.setLongDescription("Long");
        bug.setStatus(Status.Assigned);
        bug.setPriority(Priority.High);
        bug.setComponent(new Component("Component 1"));
        bug.setOwner(velma);
        bug.setDueDate(Date.from(Instant.parse("2026-12-31T00:00:00Z")));
        bug.setPercentComplete(0.25f);
        return bug;
    }

    @Test
    void showsEveryFieldAsTheFormDoesInTheFormsOrder() {
        Map<String, String> shown = history.shown(everyField());

        assertThat(shown).containsExactly(Map.entry("shortDescription", "Short"), Map.entry("longDescription", "Long"),
                Map.entry("status", "Assigned"), Map.entry("priority", "High"), Map.entry("component", "Component 1"),
                Map.entry("owner", "velma"), Map.entry("dueDate", "2026-12-31"), Map.entry("percentComplete", "25%"));
    }

    @Test
    void showsAFieldLeftEmptyAsNone() {
        Map<String, String> shown = history.shown(new Bug());

        assertThat(shown).hasSize(8).allSatisfy((field, value) -> assertThat(value).as(field).isNull());
    }

    @Test
    void recordsOnlyTheFieldsASaveChangedByWhomAndWhen() {
        Map<String, String> before = history.shown(everyField());
        Map<String, String> after = new LinkedHashMap<>(before);
        after.put("status", "Resolved");
        after.put("percentComplete", null);

        history.recordSave(4, before, after, velma);

        BugChange change = history.of(4).getFirst();
        assertThat(change.author()).isSameAs(velma);
        assertThat(change.changedDate()).isEqualTo(Instant.parse("2026-12-16T09:00:00.123Z"));
        assertThat(change.changes()).containsExactly(new FieldChange("status", "Assigned", "Resolved"),
                new FieldChange("percentComplete", "25%", null));
    }

    @Test
    void recordsNothingForASaveThatChangedNothing() {
        Map<String, String> shown = history.shown(everyField());

        history.recordSave(4, shown, new LinkedHashMap<>(shown), velma);

        assertThat(history.of(4)).isEmpty();
    }

    @Test
    void recordsAFileAdded() {
        history.recordAttachment(4, "notes.txt", null);

        assertThat(history.of(4)).singleElement()
                .satisfies(c -> assertThat(c.changes()).containsExactly(new FieldChange("attachment", null, "notes.txt")));
    }
}
