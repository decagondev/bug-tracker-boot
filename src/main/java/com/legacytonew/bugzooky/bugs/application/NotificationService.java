package com.legacytonew.bugzooky.bugs.application;

import com.legacytonew.bugzooky.bugs.application.port.NotificationStore;
import com.legacytonew.bugzooky.bugs.domain.Notification;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * Notifications (W22.S2, ADR-024): a change or a comment on a bug notifies each person who watches it then,
 * never whoever made it. Each person lists theirs, newest first, and marks them read.
 */
@Service
public class NotificationService {

    /** How many of a person's notifications are listed, the newest. */
    public static final int LISTED = 50;

    private final NotificationStore notifications;
    private final BugService bugs;
    private final WatchService watching;
    private final Clock clock;

    public NotificationService(NotificationStore notifications, BugService bugs, WatchService watching, Clock clock) {
        this.notifications = notifications;
        this.bugs = bugs;
        this.watching = watching;
        this.clock = clock;
    }

    /** Notifies the bug's watchers of what was done to it, but whoever did it. */
    @EventListener
    public void on(BugActivity activity) {
        Integer actor = activity.actor() == null ? null : activity.actor().getId();
        bugs.find(activity.bugId()).ifPresent(bug -> watching.watchers(bug).stream()
                .filter(p -> !p.getId().equals(actor))
                .forEach(p -> notifications.add(p.getId(), activity.bugId(), activity.kind(), actor,
                        clock.instant().truncatedTo(ChronoUnit.MILLIS))));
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
