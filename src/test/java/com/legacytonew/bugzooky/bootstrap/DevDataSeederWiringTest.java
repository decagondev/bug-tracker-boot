package com.legacytonew.bugzooky.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.components.application.port.ComponentRepository;
import com.legacytonew.bugzooky.people.application.port.PersonRepository;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** In the running app, Spring wires the in-memory adapters to the ports and the seeder fills them. */
class DevDataSeederWiringTest extends BugzookyWebTest {

    @Autowired
    ComponentRepository components;

    @Autowired
    PersonRepository people;

    @Autowired
    BugRepository bugs;

    @Test
    void theAppStartsWithTheSeedInTheNewRepositories() {
        assertThat(components.findAll()).hasSize(5);
        assertThat(people.findAll()).hasSize(6);
        assertThat(bugs.findAll()).hasSize(5);
        assertThat(people.findByUsername("scooby")).hasValueSatisfying(p -> assertThat(p.getId()).isZero());
        assertThat(bugs.findById(4)).hasValueSatisfying(b -> assertThat(b.getOwner().getUsername()).isEqualTo("fred"));
    }
}
