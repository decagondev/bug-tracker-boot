package com.legacytonew.bugzooky.bugs.adapter;

import com.legacytonew.bugzooky.bugs.application.port.NotificationStore;
import com.legacytonew.bugzooky.bugs.domain.Notification;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Notifications in memory (W22.S2), with {@code bugzooky.storage=memory}, as the other in-memory stores. */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryNotificationStore implements NotificationStore {

    private static final Comparator<Notification> NEWEST = Comparator.comparing(Notification::createdDate)
            .thenComparingInt(Notification::id).reversed();

    private final List<Notification> notifications = new ArrayList<>();
    private int nextId;

    @Override
    public synchronized List<Notification> of(int personId) {
        return notifications.stream().filter(n -> n.personId() == personId).sorted(NEWEST).toList();
    }

    @Override
    public synchronized Notification add(int personId, int bugId, String kind, Integer actorId, Instant createdDate) {
        Notification added = new Notification(nextId++, personId, bugId, kind, actorId, createdDate, false);
        notifications.add(added);
        return added;
    }

    @Override
    public synchronized void markRead(int personId, Collection<Integer> ids) {
        notifications.replaceAll(n -> n.personId() == personId && (ids == null || ids.contains(n.id()))
                ? new Notification(n.id(), n.personId(), n.bugId(), n.kind(), n.actorId(), n.createdDate(), true)
                : n);
    }

    @Override
    public synchronized void deleteAll() {
        notifications.clear();
        nextId = 0;
    }
}
