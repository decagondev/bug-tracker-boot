package com.legacytonew.bugzooky.people.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.people.domain.Person;
import org.junit.jupiter.api.Test;

class InMemoryPersonRepositoryTest {

    private final InMemoryPersonRepository people = new InMemoryPersonRepository();

    @Test
    void usernamesMatchIgnoringCaseLikeTheLegacyLogin() {
        Person scooby = people.save(new Person("scooby", "pw", "Scooby", "Doo", "s@example.test"));

        assertThat(people.findByUsername("SCOOBY")).containsSame(scooby);
        assertThat(people.findByUsername("scoob")).isEmpty();
        assertThat(people.findByUsername(null)).isEmpty();
    }

    @Test
    void deletingAPersonLeavesTheObjectIntactForBugsThatStillPointAtIt() {
        Person fred = people.save(new Person("fred", "pw", "Fred", "Jones", "f@example.test"));
        people.deleteById(fred.getId());
        people.deleteById(99);

        assertThat(people.findAll()).isEmpty();
        assertThat(fred.getUsername()).isEqualTo("fred");
    }

    @Test
    void equalityIsByIdOnceSaved() {
        Person a = people.save(new Person("a", "pw", "A", "A", "a@example.test"));
        Person copy = new Person("other", "pw", "O", "O", "o@example.test");
        copy.setId(a.getId());

        assertThat(copy).isEqualTo(a).hasSameHashCodeAs(a);
        assertThat(new Person()).isNotEqualTo(new Person());
        assertThat(a.toString()).doesNotContain("pw");
    }

    @Test
    void holdsWhatThePeopleFormEdits() {
        Person p = new Person();
        p.setUsername("daphne");
        p.setPassword("secret");
        p.setFirstName("Daphne");
        p.setLastName("Blake");
        p.setEmail("d@example.test");
        people.save(p);
        p.setEmail("new@example.test");

        assertThat(people.findById(p.getId())).hasValueSatisfying(stored -> {
            assertThat(stored.getPassword()).isEqualTo("secret");
            assertThat(stored.getFirstName()).isEqualTo("Daphne");
            assertThat(stored.getLastName()).isEqualTo("Blake");
            assertThat(stored.getEmail()).as("stored as given, like the legacy manager").isEqualTo("new@example.test");
        });
    }
}
