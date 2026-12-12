package com.legacytonew.bugzooky.people.application;

import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import java.util.List;

import com.legacytonew.bugzooky.identity.application.AuthService;
import com.legacytonew.bugzooky.people.adapter.InMemoryPersonRepository;
import com.legacytonew.bugzooky.people.application.port.PersonRepository;
import com.legacytonew.bugzooky.people.domain.Person;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/** People changes reach the repository (BUG-030; see BugServiceSavesTest). */
class PersonServiceSavesTest {

    private final PersonRepository repository = spy(new InMemoryPersonRepository());
    private final PersonService people = new PersonService(repository, com.legacytonew.bugzooky.support.SeededModules.PASSWORDS);

    @Test
    void BUG030_everyRowOnTheAdminPageIsSavedThenTheTickedOnesDeleted() {
        Person existing = repository.save(new Person("fred", "pw", "Fred", "Jones", "f@example.test"));
        Person other = repository.save(new Person("velma", "pw", "Velma", "Dinkley", "v@example.test"));
        clearInvocations(repository);
        existing.setEmail("new@example.test");
        Person added = new Person("new", null, "New", "Person", "n@example.test");

        people.saveAndDelete(List.of(existing, added), new int[] {other.getId()});

        InOrder order = inOrder(repository);
        order.verify(repository).save(existing);
        order.verify(repository).save(added);
        order.verify(repository).deleteById(other.getId());
    }

    @Test
    void BUG030_anEditedPersonAndARegistrationAreSaved() {
        Person existing = repository.save(new Person("fred", "pw", "Fred", "Jones", "f@example.test"));
        clearInvocations(repository);
        existing.setFirstName("Freddie");
        Person registering = new Person("newuser", "secret", "New", "User", null);

        people.save(existing);
        new AuthService(people).register(registering);

        verify(repository).save(existing);
        verify(repository).save(registering);
    }
}
