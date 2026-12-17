package com.legacytonew.bugzooky.bugs.application;

import com.legacytonew.bugzooky.bugs.application.port.NotificationStore;
import com.legacytonew.bugzooky.bugs.domain.Notification;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import com.legacytonew.bugzooky.people.application.PersonService;
import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.List;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * Notifications (W22.S2, ADR-024): a change or a comment on a bug notifies each person who watches it then,
 * never whoever made it; an {@code @username} in a comment notifies that person as a mention (W22.S3). Each person lists theirs, newest first, and marks them read.
 */
@Service
public class NotificationService {

    /** How many of a person's notifications are listed, the newest. */
    public static final int LISTED = 50;

    private final NotificationStore notifications;
    private final BugService bugs;
    private final WatchService watching;
    private final PersonService people;
    private final Clock clock;

    public NotificationService(NotificationStore notifications, BugService bugs, WatchService watching,
            PersonService people, Clock clock) {
        this.notifications = notifications;
        this.bugs = bugs;
        this.watching = watching;
        this.people = people;
        this.clock = clock;
    }

    /**
     * Notifies those the activity newly mentions, as a mention, and then, but for an edit, the bug's other
     * watchers; never whoever did it.
     */
    @EventListener
    public void on(BugActivity activity) {
        Integer actor = activity.actor() == null ? null : activity.actor().getId();
        bugs.find(activity.bugId()).ifPresent(bug -> {
            // Whoever did it is told nothing: a null actor (nobody signed in) is nobody's id.
            Set<Integer> told = new HashSet<>();
            told.add(actor);
            activity.mentions().stream().map(people::findByUsername).flatMap(Optional::stream)
                    .filter(p -> told.add(p.getId()))
                    .forEach(p -> add(p, activity, BugActivity.MENTION, actor));
            if (!activity.kind().equals(BugActivity.EDIT)) {
                watching.watchers(bug).stream().filter(p -> told.add(p.getId()))
                        .forEach(p -> add(p, activity, activity.kind(), actor));
            }
        });
    }

    private void add(Person person, BugActivity activity, String kind, Integer actor) {
        notifications.add(person.getId(), activity.bugId(), kind, actor, clock.instant().truncatedTo(ChronoUnit.MILLIS));
    }

    /** The person's newest notifications, newest first. */
    public List<Notification> of(Person person) {
        return notifications.of(person.getId()).stream().limit(LISTED).toList();
    }

    /** How many of the person's notifications are unread, listed or not. */
    public int unread(Person person) {
        return (int) notifications.of(person.getId()).stream().filter(n -> !n.read()).count();
    }

    /** Marks the person's notifications read: those ids of theirs, or all of them if null. */
    public void markRead(Person person, Collection<Integer> ids) {
        notifications.markRead(person.getId(), ids);
    }
}
