package com.legacytonew.bugzooky.bugs.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.domain.Notification;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** W22.S2: notifications in memory, as the database keeps them: newest first, marked read one or all. */
class InMemoryNotificationStoreTest {

    private static final Instant EARLY = Instant.parse("2026-12-17T09:00:00Z");
    private static final Instant LATE = Instant.parse("2026-12-17T10:00:00Z");

    private final InMemoryNotificationStore store = new InMemoryNotificationStore();

    @Test
    void listsAPersonsNewestFirstThenByIdWithIdsFromZero() {
        Notification first = store.add(1, 2, "comment", 0, EARLY);
        Notification late = store.add(1, 3, "change", null, LATE);
        Notification sameTime = store.add(1, 2, "change", 0, EARLY);
        store.add(4, 2, "comment", 0, LATE);

        assertThat(first.id()).isZero();
        assertThat(first.read()).isFalse();
        assertThat(store.of(1)).extracting(Notification::id).containsExactly(late.id(), sameTime.id(), first.id());
        assertThat(store.of(5)).isEmpty();
    }

    @Test
    void marksTheIdsGivenOrAllOfAPersonsReadAndNobodyElses() {
        Notification one = store.add(1, 2, "comment", 0, EARLY);
        Notification two = store.add(1, 2, "comment", 0, LATE);
        Notification theirs = store.add(4, 2, "comment", 0, LATE);

        store.markRead(1, List.of(one.id(), theirs.id()));
        assertThat(store.of(1)).extracting(Notification::read).containsExactly(false, true);
        assertThat(store.of(4)).extracting(Notification::read).containsExactly(false);

        store.markRead(1, null);
        assertThat(store.of(1)).extracting(Notification::read).containsExactly(true, true);
        assertThat(store.of(4)).extracting(Notification::read).containsExactly(false);
        assertThat(store.of(1).get(0)).isEqualTo(new Notification(two.id(), 1, 2, "comment", 0, LATE, true));
    }

    @Test
    void deleteAllEmptiesItAndIdsStartAgainFromZero() {
        store.add(1, 2, "comment", 0, EARLY);

        store.deleteAll();

        assertThat(store.of(1)).isEmpty();
        assertThat(store.add(1, 2, "comment", 0, EARLY).id()).isZero();
    }
}
