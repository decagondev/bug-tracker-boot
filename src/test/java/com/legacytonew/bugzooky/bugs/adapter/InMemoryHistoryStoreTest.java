package com.legacytonew.bugzooky.bugs.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.domain.BugChange;
import com.legacytonew.bugzooky.bugs.domain.FieldChange;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** W19.S5: the bugs' changes in memory, as the database keeps them: ids from 0, each bug's oldest first. */
class InMemoryHistoryStoreTest {

    private final InMemoryHistoryStore store = new InMemoryHistoryStore();
    private final Person scooby = new Person("scooby", "hash", "Scooby", "Doo", "scooby@mystery.machine.tv");
    private final Instant now = Instant.parse("2026-12-16T09:00:00Z");
    private final List<FieldChange> status = List.of(new FieldChange("status", "New", "Assigned"));

    @Test
    void keepsEachBugsChangesOldestFirstWithIdsFromZero() {
        BugChange first = store.add(2, scooby, now, status);
        store.add(3, scooby, now, status);
        store.add(2, null, now.plusSeconds(1), List.of(new FieldChange("attachment", null, "notes.txt")));

        assertThat(first.id()).isZero();
        assertThat(first.changes()).isEqualTo(status);
        assertThat(store.of(2)).extracting(c -> c.changes().getFirst().field()).containsExactly("status", "attachment");
        assertThat(store.of(3)).extracting(BugChange::id).containsExactly(1);
    }

    @Test
    void deleteAllEmptiesItAndIdsStartAgainFromZero() {
        store.add(2, scooby, now, status);

        store.deleteAll();

        assertThat(store.of(2)).isEmpty();
        assertThat(store.add(2, scooby, now, status).id()).isZero();
    }
}
