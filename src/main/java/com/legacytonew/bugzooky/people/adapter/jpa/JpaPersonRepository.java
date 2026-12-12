package com.legacytonew.bugzooky.people.adapter.jpa;

import com.legacytonew.bugzooky.people.application.port.PersonRepository;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.shared.jpa.IdSequence;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * The people in the database (W5.S1, ADR-015), with {@code bugzooky.storage=jpa}. Each call hands out new
 * objects: a change is kept only when it is saved, which the services always do.
 */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "jpa")
@Transactional
public class JpaPersonRepository implements PersonRepository {

    private final PersonRows rows;
    private final IdSequence ids;

    JpaPersonRepository(PersonRows rows, JdbcClient jdbc) {
        this.rows = rows;
        this.ids = new IdSequence(jdbc, "person");
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Person> findById(int id) {
        return rows.findByIdAndDeletedFalse(id).map(PersonRow::toPerson);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Person> findEvenIfDeleted(int id) {
        return rows.findById(id).map(PersonRow::toPerson);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Person> findByUsername(String username) {
        return username == null ? Optional.empty()
                : rows.findFirstByUsernameIgnoreCaseAndDeletedFalseOrderByIdAsc(username).map(PersonRow::toPerson);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Person> findAll() {
        return rows.findByDeletedFalseOrderByIdAsc().stream().map(PersonRow::toPerson).toList();
    }

    @Override
    public Person save(Person person) {
        if (person.getId() == null) {
            person.setId(ids.next());
        } else {
            ids.passed(person.getId());
        }
        rows.save(PersonRow.of(person));
        return person;
    }

    @Override
    public void deleteById(int id) {
        rows.findById(id).ifPresent(PersonRow::markDeleted); // kept for the bugs that name it (BHV-040)
    }

    @Override
    public void deleteAll() {
        rows.deleteAllInBatch();
        ids.restart();
    }
}
