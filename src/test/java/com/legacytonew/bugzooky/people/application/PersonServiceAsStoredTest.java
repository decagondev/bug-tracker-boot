package com.legacytonew.bugzooky.people.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.people.adapter.InMemoryPersonRepository;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.SeededModules;
import java.util.List;
import org.junit.jupiter.api.Test;

/** W5.S1: a person held since earlier, such as the login's, is read again as stored. */
class PersonServiceAsStoredTest {

    private final PersonService people = new PersonService(new InMemoryPersonRepository(), SeededModules.PASSWORDS);

    private static Person heldCopyOf(Person stored) {
        Person held = new Person(stored.getUsername(), null, stored.getFirstName(), stored.getLastName(), null);
        held.setId(stored.getId());
        return held;
    }

    @Test
    void aStoredPersonIsReadAgain() {
        Person stored = people.save(new Person("fred", null, "Fred", "Jones", null));
        Person held = heldCopyOf(stored);
        stored.setFirstName("Freddie");
        people.saveAndDelete(List.of(stored), null);

        assertThat(people.asStored(held)).isSameAs(stored).extracting(Person::getFirstName).isEqualTo("Freddie");
    }

    @Test
    void aDeletedPersonIsKeptAsHeld() {
        Person held = heldCopyOf(people.save(new Person("velma", null, "Velma", "Dinkly", null)));
        people.saveAndDelete(List.of(), new int[] {held.getId()});

        assertThat(people.asStored(held)).isSameAs(held);
    }

    @Test
    void aPersonNeverSavedIsKeptAsHeld() {
        Person unsaved = new Person("nobody", null, "No", "Body", null);
        people.save(new Person("first", null, "F", "S", null)); // id 0, which an unsaved person must not match

        assertThat(people.asStored(unsaved)).isSameAs(unsaved);
    }
}
