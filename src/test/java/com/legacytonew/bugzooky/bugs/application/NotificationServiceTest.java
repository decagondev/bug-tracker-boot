package com.legacytonew.bugzooky.bugs.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.adapter.InMemoryCommentStore;
import com.legacytonew.bugzooky.bugs.adapter.InMemoryHistoryStore;
import com.legacytonew.bugzooky.bugs.adapter.InMemoryNotificationStore;
import com.legacytonew.bugzooky.bugs.adapter.InMemoryWatchStore;
import com.legacytonew.bugzooky.bugs.domain.FieldChange;
import com.legacytonew.bugzooky.bugs.domain.Notification;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.SeededModules;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * W22.S2 (ADR-024): a change or a comment notifies the bug's watchers but whoever made it; a person's are
 * listed newest first, at most 50, counted unread, and marked read. History and comments tell of what they keep.
 */
class NotificationServiceTest {

    private final SeededModules seeded = new SeededModules();
    private final CommentService comments = new CommentService(new InMemoryCommentStore(), seeded.clock);
    private final WatchService watching = new WatchService(new InMemoryWatchStore(), comments, seeded.people);
    private final NotificationService notifications = new NotificationService(new InMemoryNotificationStore(),
            seeded.bugs, watching, seeded.people, seeded.clock);

    private Person person(int id) {
        return seeded.people.find(id).orElseThrow();
    }

    private List<String> of(int person) {
        return notifications.of(person(person)).stream()
                .map(n -> n.kind() + " #" + n.bugId() + " by " + n.actorId() + (n.read() ? " read" : "")).toList();
    }

    @Test
    void notifiesEachWatcherButWhoeverDidIt() {
        watching.choose(2, person(4), true);
        watching.choose(2, person(0), true);

        notifications.on(new BugActivity(2, BugActivity.CHANGE, person(0)));

        assertThat(of(1)).containsExactly("change #2 by 0");
        assertThat(of(4)).containsExactly("change #2 by 0");
        assertThat(of(0)).isEmpty();
        assertThat(notifications.of(person(1)).get(0).createdDate()).isEqualTo(SeededModules.NOW);
    }

    @Test
    void somethingDoneByNobodySignedInNotifiesEveryWatcherAndAnUnknownBugNobody() {
        notifications.on(new BugActivity(2, BugActivity.COMMENT, null));
        notifications.on(new BugActivity(99, BugActivity.COMMENT, null));

        assertThat(of(1)).containsExactly("comment #2 by null");
    }

    @Test
    void listsTheNewestFiftyAndCountsEveryUnread() {
        for (int i = 0; i < 52; i++) {
            notifications.on(new BugActivity(2, BugActivity.COMMENT, person(0)));
        }

        List<Notification> listed = notifications.of(person(1));
        assertThat(listed).hasSize(NotificationService.LISTED);
        assertThat(listed.get(0).id()).isEqualTo(51);
        assertThat(notifications.unread(person(1))).isEqualTo(52);

        notifications.markRead(person(1), List.of(51, 50));
        assertThat(notifications.unread(person(1))).isEqualTo(50);
        notifications.markRead(person(1), null);
        assertThat(notifications.unread(person(1))).isZero();
    }

    @Test
    void aMentionIsHeardOnceInPlaceOfTheCommentAndNeverByWhoeverWroteIt() {
        watching.choose(2, person(4), true);

        notifications.on(new BugActivity(2, BugActivity.COMMENT, person(0),
                java.util.Set.of("velma", "shaggy", "scooby", "nobody")));

        assertThat(of(4)).containsExactly("mention #2 by 0");
        assertThat(of(1)).containsExactly("mention #2 by 0");
        assertThat(of(0)).isEmpty();
        assertThat(of(3)).isEmpty();
    }

    @Test
    void anEditIsHeardOnlyByThoseItNewlyMentionsAndAMentionByNobodySignedInByAll() {
        watching.choose(2, person(4), true);

        notifications.on(new BugActivity(2, BugActivity.EDIT, person(0), java.util.Set.of("daphne")));
        notifications.on(new BugActivity(2, BugActivity.EDIT, null, java.util.Set.of("scooby")));

        assertThat(of(3)).containsExactly("mention #2 by 0");
        assertThat(of(0)).containsExactly("mention #2 by null");
        assertThat(of(1)).isEmpty();
        assertThat(of(4)).isEmpty();
    }

    @Test
    void anEditTellsWhoItNewlyMentions() {
        List<Object> told = new ArrayList<>();
        comments.setEvents(told::add);
        var written = comments.add(4, person(2), "To @velma");

        comments.edit(written, "To @velma and @daphne");

        assertThat(told).containsExactly(new BugActivity(4, "comment", person(2), java.util.Set.of("velma")),
                new BugActivity(4, "edit", person(2), java.util.Set.of("daphne")));
    }

    @Test
    void historyAndCommentsTellOfWhatTheyKeepAndNotOfANoChangeSave() {
        List<Object> told = new ArrayList<>();
        HistoryService history = new HistoryService(new InMemoryHistoryStore(), seeded.clock);
        history.setEvents(told::add);
        comments.setEvents(told::add);

        history.recordSave(2, Map.of("status", "New"), Map.of("status", "New"), person(0));
        history.recordSave(2, Map.of("status", "New"), Map.of("status", "Assigned"), person(0));
        history.recordAttachment(3, "trace.txt", person(1));
        comments.add(4, person(2), "Hi");

        assertThat(told).containsExactly(new BugActivity(2, "change", person(0)),
                new BugActivity(3, "change", person(1)), new BugActivity(4, "comment", person(2)));
        assertThat(history.of(2)).extracting(c -> c.changes()).containsExactly(
                List.of(new FieldChange("status", "New", "Assigned")));
    }
}
