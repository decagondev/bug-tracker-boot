package com.legacytonew.bugzooky.bugs.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.domain.Comment;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** W19.S3: the comments in memory, as the database keeps them: ids from 0, each bug's oldest first. */
class InMemoryCommentStoreTest {

    private final InMemoryCommentStore store = new InMemoryCommentStore();
    private final Person scooby = new Person("scooby", "hash", "Scooby", "Doo", "scooby@mystery.machine.tv");
    private final Instant now = Instant.parse("2026-12-16T09:00:00Z");

    @Test
    void keepsEachBugsCommentsOldestFirstWithIdsFromZero() {
        Comment first = store.add(2, scooby, now, "First");
        store.add(3, scooby, now, "Elsewhere");
        store.add(2, null, now.plusSeconds(1), "Second");

        assertThat(first.id()).isZero();
        assertThat(store.of(2)).extracting(Comment::text).containsExactly("First", "Second");
        assertThat(store.of(3)).extracting(Comment::id).containsExactly(1);
    }

    @Test
    void findsTheBugsWithACommentHoldingTheTextCaseIgnored() {
        store.add(2, scooby, now, "Seen after the NARWHAL upgrade");
        store.add(3, scooby, now, "Unrelated");
        store.add(4, scooby, now, "narwhal again");

        assertThat(store.bugsMentioning("narwhal")).containsExactlyInAnyOrder(2, 4);
        assertThat(store.bugsMentioning("zebra")).isEmpty();
    }

    @Test
    void findsChangesAndDeletesOneComment() {
        Comment first = store.add(2, scooby, now, "First");
        Comment other = store.add(3, scooby, now, "Other");

        Comment edited = store.edit(first, "Changed", now.plusSeconds(5));

        assertThat(edited).isEqualTo(new Comment(0, 2, scooby, now, "Changed", now.plusSeconds(5)));
        assertThat(store.find(0)).contains(edited);
        assertThat(store.find(1)).contains(other);
        assertThat(store.find(9)).isEmpty();
        store.delete(0);
        assertThat(store.of(2)).isEmpty();
        assertThat(store.of(3)).containsExactly(other);
    }

    @Test
    void deleteAllEmptiesItAndIdsStartAgainFromZero() {
        store.add(2, scooby, now, "Gone");

        store.deleteAll();

        assertThat(store.of(2)).isEmpty();
        assertThat(store.add(2, scooby, now, "Again").id()).isZero();
    }
}
