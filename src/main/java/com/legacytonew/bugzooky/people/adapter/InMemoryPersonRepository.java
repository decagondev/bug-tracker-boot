package com.legacytonew.bugzooky.people.adapter;

import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.people.application.port.PersonRepository;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.shared.SequencedStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** People in memory, lost on restart like the legacy app's (BHV-046, until DEV-006). */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryPersonRepository implements PersonRepository {

    private final SequencedStore<Person> store = new SequencedStore<>(Person::getId, Person::setId);

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public Optional<Person> findById(int id) {
        return store.find(id);
    }

    @Override
    public Optional<Person> findEvenIfDeleted(int id) {
        return store.findEvenIfDeleted(id);
    }

    @Override
    public Optional<Person> findByUsername(String username) {
        return username == null ? Optional.empty()
                : store.first(p -> p.getUsername() != null && p.getUsername().equalsIgnoreCase(username));
    }

    @Override
    public List<Person> findAll() {
        return store.all();
    }

    @Override
    public Person save(Person person) {
        return store.save(person);
    }

    @Override
    public void deleteById(int id) {
        store.delete(id);
    }
}
