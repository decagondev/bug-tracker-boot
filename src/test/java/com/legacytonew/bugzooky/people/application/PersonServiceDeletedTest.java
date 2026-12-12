package com.legacytonew.bugzooky.people.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.people.adapter.InMemoryPersonRepository;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.SeededModules;
import java.util.List;
import org.junit.jupiter.api.Test;

/** W5.S2 (BHV-040): a deleted person is gone from the service but still found for the bugs they own. */
class PersonServiceDeletedTest {

    private final PersonService people = new PersonService(new InMemoryPersonRepository(), SeededModules.PASSWORDS);

    @Test
    void aDeletedPersonIsFoundOnlyEvenIfDeleted() {
        int id = people.save(new Person("gone", null, "Gone", "Away", null)).getId();
        people.saveAndDelete(List.of(), new int[] {id});

        assertThat(people.find(id)).isEmpty();
        assertThat(people.findEvenIfDeleted(id)).map(Person::getUsername).hasValue("gone");
    }
}
