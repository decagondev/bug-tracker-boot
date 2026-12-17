package com.legacytonew.bugzooky.bugs.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.adapter.InMemoryCommentStore;
import com.legacytonew.bugzooky.bugs.domain.Comment;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** W19.S3: a comment is added as written now, to the millisecond, and listed with the bug's others. */
class CommentServiceTest {

    private final CommentService comments = new CommentService(new InMemoryCommentStore(),
            Clock.fixed(Instant.parse("2026-12-16T09:00:00.123456Z"), ZoneOffset.UTC));
    private final Person velma = new Person("velma", "pw", "Velma", "Dinkly", "v@example.test");

    @Test
    void addsACommentAsWrittenNowAndListsIt() {
        Comment added = comments.add(4, velma, "Seen it");

        assertThat(added.createdDate()).isEqualTo(Instant.parse("2026-12-16T09:00:00.123Z"));
        assertThat(added.author()).isSameAs(velma);
        assertThat(comments.of(4)).containsExactly(added);
        assertThat(comments.of(5)).isEmpty();
        assertThat(comments.bugsMentioning("seen")).containsExactly(4);
    }
}
