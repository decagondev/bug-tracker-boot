package com.legacytonew.bugzooky.people.application.port;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.shared.DeletableRepositoryContract;
import org.junit.jupiter.api.Test;

/**
 * The contract every {@link PersonRepository} must pass, including the username lookup that login and
 * registration use. The legacy {@code PersonManager.getPerson(String)} matched with
 * {@code equalsIgnoreCase}, walking the people in id order and returning the first match.
 */
public abstract class PersonRepositoryContract extends DeletableRepositoryContract<Person, PersonRepository> {

    @Override protected Person newEntity(String label) {
        return new Person(label, "pw-" + label, "First " + label, "Last " + label, label + "@example.test");
    }
    @Override protected String labelOf(Person p) { return p.getUsername(); }
    @Override protected void relabel(Person p, String label) { p.setUsername(label); }
    @Override protected void setId(Person p, int id) { p.setId(id); }
    @Override protected Integer idOf(Person p) { return p.getId(); }
    @Override protected Person save(Person p) { return repository.save(p); }
    @Override protected Optional<Person> findById(int id) { return repository.findById(id); }
    @Override protected List<Person> findAll() { return repository.findAll(); }
    @Override protected void deleteAll() { repository.deleteAll(); }
    @Override protected void deleteById(int id) { repository.deleteById(id); }
    @Override protected Optional<Person> findEvenIfDeleted(int id) { return repository.findEvenIfDeleted(id); }

    @Test
    void everyFieldIsKept() {
        int id = save(new Person("daphne", "secret", "Daphne", "Blake", "d@example.test")).getId();

        assertThat(repository.findById(id)).hasValueSatisfying(p -> {
            assertThat(p.getUsername()).isEqualTo("daphne");
            assertThat(p.getPassword()).as("stored as given until DEV-005 hashes it").isEqualTo("secret");
            assertThat(p.getFirstName()).isEqualTo("Daphne");
            assertThat(p.getLastName()).isEqualTo("Blake");
            assertThat(p.getEmail()).isEqualTo("d@example.test");
        });
    }

    @Test
    void aUsernameIsFoundIgnoringCase() {
        save(newEntity("shaggy"));
        int scooby = save(newEntity("scooby")).getId();

        assertThat(repository.findByUsername("SCOOBY")).map(Person::getId).hasValue(scooby);
        assertThat(repository.findByUsername("Scooby")).map(Person::getId).hasValue(scooby);
    }

    @Test
    void onlyAWholeUsernameMatches() {
        save(newEntity("scooby"));

        assertThat(repository.findByUsername("scoob")).isEmpty();
        assertThat(repository.findByUsername("scooby ")).isEmpty();
        assertThat(repository.findByUsername("nobody")).isEmpty();
    }

    @Test
    void noUsernameFindsNobody() {
        save(newEntity("scooby"));

        assertThat(repository.findByUsername(null)).isEmpty();
    }

    @Test
    void aRenameIsFoundByTheNewUsernameOnly() {
        Person p = save(newEntity("fred"));
        p.setUsername("freddie");
        save(p);

        assertThat(repository.findByUsername("freddie")).map(Person::getId).hasValue(p.getId());
        assertThat(repository.findByUsername("fred")).isEmpty();
    }

    @Test
    void aDeletedPersonIsNotFoundByUsername() {
        Person p = save(newEntity("velma"));

        deleteById(p.getId());

        assertThat(repository.findByUsername("velma")).isEmpty();
    }

    @Test
    void whenTwoUsernamesDifferOnlyInCaseTheLowestIdWins() {
        int first = save(newEntity("Scrappy")).getId();
        save(newEntity("scrappy"));

        assertThat(repository.findByUsername("SCRAPPY")).as("the legacy loop returned the first in id order")
                .map(Person::getId).hasValue(first);
    }
}
