package com.legacytonew.bugzooky.people.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.people.application.port.PersonRepository;
import com.legacytonew.bugzooky.people.application.port.PersonRepositoryContract;
import com.legacytonew.bugzooky.people.domain.Person;
import org.junit.jupiter.api.Test;

class InMemoryPersonRepositoryTest extends PersonRepositoryContract {

    @Override
    protected PersonRepository newRepository() {
        return new InMemoryPersonRepository();
    }

    @Test
    void returnsTheStoredObjectItselfSoAChangeIsSeenWithoutASave() {
        Person p = repository.save(new Person("daphne", "secret", "Daphne", "Blake", "d@example.test"));
        p.setEmail("new@example.test");

        assertThat(repository.findById(p.getId())).containsSame(p);
        assertThat(repository.findByUsername("daphne").orElseThrow().getEmail())
                .as("the legacy managers shared objects the same way (BUG-023 depends on it)")
                .isEqualTo("new@example.test");
    }

    @Test
    void equalityIsByIdOnceSaved() {
        Person a = repository.save(new Person("a", "pw", "A", "A", "a@example.test"));
        Person copy = new Person("other", "pw", "O", "O", "o@example.test");
        copy.setId(a.getId());

        assertThat(copy).isEqualTo(a).hasSameHashCodeAs(a);
        assertThat(new Person()).isNotEqualTo(new Person());
        assertThat(a.toString()).doesNotContain("pw");
    }
}
