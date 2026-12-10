package com.legacytonew.bugzooky.people.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.SeededModules;
import org.junit.jupiter.api.Test;

class PersonServiceTest {

    private final SeededModules app = new SeededModules();
    private final PersonService people = app.people;

    @Test
    void findsPeopleByIdAndByUsernameIgnoringCase() {
        assertThat(people.findAll()).extracting(Person::getUsername)
                .containsExactly("scooby", "shaggy", "scrappy", "daphne", "velma", "fred");
        assertThat(people.find(5)).hasValueSatisfying(p -> assertThat(p.getUsername()).isEqualTo("fred"));
        assertThat(people.findByUsername("Velma")).hasValueSatisfying(p -> assertThat(p.getId()).isEqualTo(4));
        assertThat(people.findByUsername("nobody")).isEmpty();
    }

    @Test
    void theAdminSaveUpdatesCreatesAndThenDeletes() {
        Person shaggy = people.find(1).orElseThrow();
        shaggy.setLastName("Rogers II");
        Person added = new Person("newbie", null, "New", "Person", "new@example.test");

        people.saveAndDelete(List.of(shaggy, added), new int[] {2, 42});

        assertThat(added.getId()).isEqualTo(6);
        assertThat(added.getPassword()).as("the admin page has no password field (BUG-009)").isNull();
        assertThat(people.findAll()).extracting(Person::getUsername)
                .containsExactly("scooby", "shaggy", "daphne", "velma", "fred", "newbie");
        assertThat(people.find(1)).hasValueSatisfying(p -> assertThat(p.getLastName()).isEqualTo("Rogers II"));
    }

    @Test
    void deletesComeAfterSavesAndNoTicksDeleteNothing() {
        Person fred = people.find(5).orElseThrow();
        fred.setFirstName("Freddie");

        people.saveAndDelete(List.of(fred), new int[] {5});
        people.saveAndDelete(List.of(), null);

        assertThat(people.find(5)).isEmpty();
        assertThat(people.findAll()).hasSize(5);
        assertThat(app.bugs.find(4).orElseThrow().getOwner().getFirstName())
                .as("bug 4 still shows its deleted owner (BHV-040)").isEqualTo("Freddie");
    }

    @Test
    void saveGivesANewPersonTheNextId() {
        assertThat(people.save(new Person("x", "pw", "X", "X", "x@example.test")).getId()).isEqualTo(6);
    }
}
