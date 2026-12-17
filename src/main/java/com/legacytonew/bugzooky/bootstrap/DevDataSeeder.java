package com.legacytonew.bugzooky.bootstrap;

import java.util.Date;
import java.util.List;

import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.bugs.application.port.CommentStore;
import com.legacytonew.bugzooky.bugs.application.port.HistoryStore;
import com.legacytonew.bugzooky.bugs.application.port.LabelStore;
import com.legacytonew.bugzooky.bugs.application.port.LinkStore;
import com.legacytonew.bugzooky.bugs.application.port.NotificationStore;
import com.legacytonew.bugzooky.bugs.application.port.WatchStore;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.components.application.port.ComponentRepository;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.port.PersonRepository;
import com.legacytonew.bugzooky.people.domain.Person;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Loads the legacy app's starting data into the new repositories: the five components, six people and
 * five bugs that {@code ComponentManager}, {@code PersonManager} and {@code BugManager} create in their
 * static initialisers, with the same ids (pinned by {@code DevDataSeederTest} against the golden seed).
 *
 * <p>Runs while the context starts, before the web server accepts a request, and only into empty
 * repositories. Since W2.S4 this is the only copy of the data: the legacy pages read and write it
 * through the services.
 *
 * <p>Only in the {@code dev} profile, the default, and the tests' (W5.S4, US-08): any other profile, such
 * as a production one on PostgreSQL, starts with what its database holds.
 */
@Service
@Profile({"dev", "test"}) // "test" is TestResetController.PROFILE, which production code must not name (GR-12)
public class DevDataSeeder implements InitializingBean {

    private final ComponentRepository components;
    private final PersonRepository people;
    private final BugRepository bugs;
    private final CommentStore comments;
    private final HistoryStore history;
    private final LabelStore labels;
    private final LinkStore links;
    private final WatchStore watches;
    private final NotificationStore notifications;
    private final PasswordEncoder passwords;
    /** Each seed password's hash, made once: the tests reseed before every test (RISK-001, W4.S5). */
    private final java.util.Map<String, String> hashes = new java.util.concurrent.ConcurrentHashMap<>();

    public DevDataSeeder(ComponentRepository components, PersonRepository people, BugRepository bugs,
            CommentStore comments, HistoryStore history, LabelStore labels, LinkStore links, WatchStore watches,
            NotificationStore notifications, PasswordEncoder passwords) {
        this.notifications = notifications;
        this.labels = labels;
        this.links = links;
        this.watches = watches;
        this.components = components;
        this.people = people;
        this.bugs = bugs;
        this.comments = comments;
        this.history = history;
        this.passwords = passwords;
    }

    @Override
    public void afterPropertiesSet() {
        if (components.findAll().isEmpty() && people.findAll().isEmpty() && bugs.findAll().isEmpty()) {
            seed();
        }
    }

    /** Empties the repositories and seeds them again, ids from 0: the test reset hook's "fresh start". */
    public synchronized void reseed() {
        comments.deleteAll();
        history.deleteAll();
        labels.deleteAll();
        links.deleteAll();
        watches.deleteAll();
        notifications.deleteAll();
        bugs.deleteAll();
        people.deleteAll();
        components.deleteAll();
        seed();
    }

    /** Adds the seed data; the repositories must be empty, so the ids come out as 0, 1, 2… */
    public void seed() {
        if (!components.findAll().isEmpty() || !people.findAll().isEmpty() || !bugs.findAll().isEmpty()) {
            throw new IllegalStateException("The seed goes into empty repositories only");
        }
        for (int i = 0; i < 5; i++) {
            components.save(new Component("Component " + i));
        }
        for (String[] p : List.of(
                new String[] {"scooby", "Scooby", "Doo"},
                new String[] {"shaggy", "Shaggy", "Rogers"},
                new String[] {"scrappy", "Scrappy", "Doo"},
                new String[] {"daphne", "Daphne", "Blake"},
                new String[] {"velma", "Velma", "Dinkly"},
                new String[] {"fred", "Fred", "Jones"})) {
            // The original's password is the username; it is stored as a BCrypt hash (RISK-001, W4.S5).
            people.save(new Person(p[0], hashes.computeIfAbsent(p[0], passwords::encode), p[1], p[2],
                    p[0] + "@mystery.machine.tv"));
        }
        bug("First ever bug in the system.", "This is a test bug, and is the first one ever made.",
                Status.Resolved, Priority.High, 0, 3);
        bug("Another bug!  Oh no!.", "How terrible - I found another bug.",
                Status.Assigned, Priority.Blocker, 2, 4);
        bug("Three bugs?  This is just getting out of hand.", "What kind of system has three bugs?  Egads.",
                Status.New, Priority.High, 0, 1);
        bug("Oh good lord - I found a fourth bug.", "That's it, you're all fired.  I need some better developers.",
                Status.New, Priority.Critical, 3, 0);
        bug("Development team gone missing.", "No, wait! I didn't mean it!  Please come back and fix the bugs!!",
                Status.New, Priority.Blocker, 2, 5);
    }

    private void bug(String shortDescription, String longDescription, Status status, Priority priority,
                     int componentId, int ownerId) {
        Bug bug = new Bug();
        bug.setShortDescription(shortDescription);
        bug.setLongDescription(longDescription);
        bug.setOpenDate(new Date());
        bug.setStatus(status);
        bug.setPriority(priority);
        bug.setComponent(components.findById(componentId).orElseThrow());
        bug.setOwner(people.findById(ownerId).orElseThrow());
        bugs.save(bug);
    }
}
