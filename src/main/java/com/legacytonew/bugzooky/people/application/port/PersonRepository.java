package com.legacytonew.bugzooky.people.application.port;

import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.people.domain.Person;

/** Where people are kept. Private to the people module: others go through its service. */
public interface PersonRepository {

    Optional<Person> findById(int id);

    /**
     * The row with this id even if it was deleted (W5.S2): bugs keep naming a deleted person, as the
     * legacy bugs kept the object (BHV-040). Lists and lookups never show a deleted one.
     */
    Optional<Person> findEvenIfDeleted(int id);

    /** The person with this username, ignoring case, as the legacy login does. */
    Optional<Person> findByUsername(String username);

    /** Everyone, sorted by id. */
    List<Person> findAll();

    /** Inserts a person without an id (giving them the next one) or replaces the one with their id. */
    Person save(Person person);

    /** Removes the person; bugs they own keep them as owner (BHV-040). Unknown ids are ignored. */
    void deleteById(int id);

    /** Removes every person and starts the ids from 0 again (the test reset hook reseeds after it). */
    void deleteAll();
}
