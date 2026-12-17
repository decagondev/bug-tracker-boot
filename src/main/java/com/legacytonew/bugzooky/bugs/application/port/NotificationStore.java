package com.legacytonew.bugzooky.bugs.application.port;

import com.legacytonew.bugzooky.bugs.domain.Notification;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

/** Where each person's notifications are kept (W22.S2). */
public interface NotificationStore {

    /** The person's notifications, newest first: by time, then by id. */
    List<Notification> of(int personId);

    /** Adds an unread notification with the next id. */
    Notification add(int personId, int bugId, String kind, Integer actorId, Instant createdDate);

    /** Marks those of the person's notifications read: the ids given, or all of them if null. */
    void markRead(int personId, Collection<Integer> ids);

    /** Empties the store; ids start again from 0 (the test reset hook's fresh start). */
    void deleteAll();
}
