package com.legacytonew.bugzooky.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.identity.application.AuthService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.components.application.port.ComponentRepository;
import com.legacytonew.bugzooky.people.application.port.PersonRepository;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * In the running app, Spring wires the in-memory adapters to the ports, the seeder fills them, and the
 * services sit on top. Read-only, so it can share the context with every other web test.
 */
class DevDataSeederWiringTest extends BugzookyWebTest {

    @Autowired
    ComponentRepository components;

    @Autowired
    PersonRepository people;

    @Autowired
    BugRepository bugs;

    @Autowired
    BugService bugService;

    @Autowired
    ComponentService componentService;

    @Autowired
    PersonService personService;

    @Autowired
    AuthService auth;

    @Autowired
    Clock clock;

    @Test
    void theServicesAreWiredToTheSeededRepositoriesAndTheSystemClock() {
        assertThat(bugService.findAll()).hasSize(5);
        assertThat(componentService.findAll()).hasSize(5);
        assertThat(personService.findAll()).hasSize(6);
        assertThat(auth.login("fred", "fred").succeeded()).isTrue();
        assertThat(clock.getZone()).isEqualTo(java.time.ZoneId.systemDefault());
    }

    @Test
    void theAppStartsWithTheSeedInTheNewRepositories() {
        assertThat(components.findAll()).hasSize(5);
        assertThat(people.findAll()).hasSize(6);
        assertThat(bugs.findAll()).hasSize(5);
        assertThat(people.findByUsername("scooby")).hasValueSatisfying(p -> assertThat(p.getId()).isZero());
        assertThat(bugs.findById(4)).hasValueSatisfying(b -> assertThat(b.getOwner().getUsername()).isEqualTo("fred"));
    }
}
