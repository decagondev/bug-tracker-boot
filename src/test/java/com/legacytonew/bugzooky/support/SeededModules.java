package com.legacytonew.bugzooky.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.legacytonew.bugzooky.bootstrap.DevDataSeeder;
import com.legacytonew.bugzooky.bugs.adapter.InMemoryBugRepository;
import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.components.adapter.InMemoryComponentRepository;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.identity.application.AuthService;
import com.legacytonew.bugzooky.people.adapter.InMemoryPersonRepository;
import com.legacytonew.bugzooky.people.application.PersonService;

/**
 * The services wired by hand over fresh in-memory repositories holding the legacy seed, with a fixed
 * clock: the same graph Spring builds, without starting Spring. One per test.
 */
public final class SeededModules {

    public static final Instant NOW = Instant.parse("2026-12-10T09:30:00Z");

    /** BCrypt at its lowest work factor, as the test profile uses (W4.S5). */
    public static final org.springframework.security.crypto.password.PasswordEncoder PASSWORDS =
            new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4);

    public final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    public final ComponentService components;
    public final PersonService people;
    public final BugService bugs;
    public final AuthService auth;

    public SeededModules() {
        InMemoryComponentRepository componentRepository = new InMemoryComponentRepository();
        InMemoryPersonRepository personRepository = new InMemoryPersonRepository();
        InMemoryBugRepository bugRepository = new InMemoryBugRepository();
        new DevDataSeeder(componentRepository, personRepository, bugRepository,
                new com.legacytonew.bugzooky.bugs.adapter.InMemoryCommentStore(),
                new com.legacytonew.bugzooky.bugs.adapter.InMemoryHistoryStore(),
                new com.legacytonew.bugzooky.bugs.adapter.InMemoryLabelStore(),
                new com.legacytonew.bugzooky.bugs.adapter.InMemoryLinkStore(),
                new com.legacytonew.bugzooky.bugs.adapter.InMemoryWatchStore(),
                new com.legacytonew.bugzooky.bugs.adapter.InMemoryNotificationStore(), PASSWORDS).afterPropertiesSet();
        components = new ComponentService(componentRepository);
        people = new PersonService(personRepository, PASSWORDS);
        bugs = new BugService(bugRepository, clock);
        auth = new AuthService(people);
    }
}
