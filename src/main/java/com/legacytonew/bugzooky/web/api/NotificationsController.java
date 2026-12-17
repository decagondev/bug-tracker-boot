package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.application.NotificationService;
import com.legacytonew.bugzooky.bugs.domain.Notification;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.security.Logins;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The signed-in person's notifications (W22.S2, ADR-024, DEV-049): listed newest first with how many are
 * unread, and marked read, some or all. Ids that aren't theirs are let be.
 */
@RestController
@RequestMapping(ApiPaths.BASE + "/notifications")
@Tag(name = "Notifications", description = "Changes and comments on the bugs you watch")
class NotificationsController {

    private final NotificationService notifications;
    private final BugService bugs;
    private final PersonService people;

    NotificationsController(NotificationService notifications, BugService bugs, PersonService people) {
        this.notifications = notifications;
        this.bugs = bugs;
        this.people = people;
    }

    @GetMapping
    NotificationsDto list() {
        return answer(me());
    }

    @PostMapping("/read")
    NotificationsDto read(@RequestBody ReadInput input) {
        Person me = me();
        notifications.markRead(me, input.ids());
        return answer(me);
    }

    private NotificationsDto answer(Person me) {
        return new NotificationsDto(notifications.unread(me), notifications.of(me).stream().map(this::dto).toList());
    }

    private NotificationDto dto(Notification n) {
        String title = bugs.find(n.bugId()).map(b -> b.getShortDescription()).orElse(null);
        PersonDto actor = n.actorId() == null ? null : people.findEvenIfDeleted(n.actorId()).map(PersonDto::of).orElse(null);
        return new NotificationDto(n.id(), n.kind(), new NotificationDto.NotifiedBugDto(n.bugId(), title), actor,
                n.createdDate(), n.read());
    }

    private Person me() {
        return people.asStored(Logins.current().orElseThrow());
    }
}
