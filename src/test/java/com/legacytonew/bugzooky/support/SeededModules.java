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

    public final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    public final ComponentService components;
    public final PersonService people;
    public final BugService bugs;
    public final AuthService auth;

    public SeededModules() {
        InMemoryComponentRepository componentRepository = new InMemoryComponentRepository();
        InMemoryPersonRepository personRepository = new InMemoryPersonRepository();
        InMemoryBugRepository bugRepository = new InMemoryBugRepository();
        new DevDataSeeder(componentRepository, personRepository, bugRepository).afterPropertiesSet();
        components = new ComponentService(componentRepository);
        people = new PersonService(personRepository);
        bugs = new BugService(bugRepository, clock);
        auth = new AuthService(people);
    }
}
