package com.legacytonew.bugzooky.people.application;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.people.application.port.PersonRepository;
import com.legacytonew.bugzooky.people.domain.Person;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** The people module's public face: listing and finding people, and the admin page's save. */
@Service
public class PersonService {

    private final PersonRepository people;
    private final PasswordEncoder passwords;

    public PersonService(PersonRepository people, PasswordEncoder passwords) {
        this.people = people;
        this.passwords = passwords;
    }

    /** A BCrypt hash, as {@link PasswordEncoder#encode} writes one. */
    private static final java.util.regex.Pattern BCRYPT = java.util.regex.Pattern.compile("\\$2[aby]?\\$\\d{2}\\$[./A-Za-z0-9]{53}");

    /** Whether a stored password is one: a password is kept only as a hash (RISK-001, W4.S5). */
    public static boolean isHashed(String password) {
        return password != null && BCRYPT.matcher(password).matches();
    }

    /** Everyone, sorted by id. */
    public List<Person> findAll() {
        return people.findAll();
    }

    public Optional<Person> find(int id) {
        return people.findById(id);
    }

    /** The person a bug names as owner, even if they were deleted since (BHV-040, W5.S2). */
    public Optional<Person> findEvenIfDeleted(int id) {
        return people.findEvenIfDeleted(id);
    }

    /** The person with this username, ignoring case (as login and registration both look it up). */
    public Optional<Person> findByUsername(String username) {
        return people.findByUsername(username);
    }

    /**
     * Saves one person: a new one gets the next id, an existing one is replaced. A password that isn't a hash
     * yet is replaced by its BCrypt hash, so the repository never holds one as typed (RISK-001, W4.S5).
     */
    public Person save(Person person) {
        if (!isHashed(person.getPassword())) {
            // No password stays none: Spring Security 7 encodes null as null (W4.S8).
            person.setPassword(passwords.encode(person.getPassword()));
        }
        return people.save(person);
    }

    /**
     * The person as stored now, for one held since earlier, such as the login's: renamed if they were
     * renamed, and as held if they were deleted, as the legacy session's own object behaved (W5.S1). With the
     * in-memory store it is the same object.
     */
    public Person asStored(Person held) {
        return held.getId() == null ? held : people.findById(held.getId()).orElse(held);
    }

    /** Whether this password is the person's: false for a person with none (DEV-009, BUG-009). */
    public boolean passwordMatches(Person person, String password) {
        // Spring Security 7 matches nothing for a null password or a null hash (W4.S8).
        return passwords.matches(password, person.getPassword());
    }

    /**
     * The admin page's save (BHV-039): first every listed person is saved, then the ticked ones are
     * deleted; bugs they own keep them as owner (BHV-040). The page gives new people a password
     * (DEV-009; it had no field for one, BUG-009). Unknown ids are ignored.
     */
    public void saveAndDelete(Collection<Person> changed, int[] deleteIds) {
        changed.forEach(this::save);
        if (deleteIds != null) {
            for (int id : deleteIds) {
                people.deleteById(id);
            }
        }
    }
}
