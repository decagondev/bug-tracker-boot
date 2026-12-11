package com.legacytonew.bugzooky.people.application;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.people.application.port.PersonRepository;
import com.legacytonew.bugzooky.people.domain.Person;
import org.springframework.stereotype.Service;

/** The people module's public face: listing and finding people, and the admin page's save. */
@Service
public class PersonService {

    private final PersonRepository people;

    public PersonService(PersonRepository people) {
        this.people = people;
    }

    /** Everyone, sorted by id. */
    public List<Person> findAll() {
        return people.findAll();
    }

    public Optional<Person> find(int id) {
        return people.findById(id);
    }

    /** The person with this username, ignoring case (as login and registration both look it up). */
    public Optional<Person> findByUsername(String username) {
        return people.findByUsername(username);
    }

    /** Saves one person: a new one gets the next id, an existing one is replaced. */
    public Person save(Person person) {
        return people.save(person);
    }

    /**
     * The admin page's save (BHV-039): first every listed person is saved, then the ticked ones are
     * deleted; bugs they own keep them as owner (BHV-040). The page gives new people a password
     * (DEV-009; it had no field for one, BUG-009). Unknown ids are ignored.
     */
    public void saveAndDelete(Collection<Person> changed, int[] deleteIds) {
        changed.forEach(people::save);
        if (deleteIds != null) {
            for (int id : deleteIds) {
                people.deleteById(id);
            }
        }
    }
}
