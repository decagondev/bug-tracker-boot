package com.legacytonew.bugzooky.identity.application;

import java.util.EnumSet;
import java.util.Set;

import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import org.springframework.stereotype.Service;

/**
 * Logging in and registering. The rules are the legacy ones, odd parts included, until their
 * deviation slices: passwords are compared in plain text (RISK-001, DEV-005). A person with no password
 * can't log in: the wrong password, where the original failed with a {@code NullPointerException}
 * (DEV-009, BUG-009).
 */
@Service
public class AuthService {

    /** What a login attempt came to; {@code person} is set only when it succeeded. */
    public record LoginResult(Outcome outcome, Person person) {

        public enum Outcome { LOGGED_IN, UNKNOWN_USERNAME, WRONG_PASSWORD }

        public boolean succeeded() {
            return outcome == Outcome.LOGGED_IN;
        }
    }

    /** What stops a registration; the page shows a message for each. */
    public enum RegistrationProblem { USERNAME_TAKEN, PASSWORDS_DIFFER }

    private final PersonService people;

    public AuthService(PersonService people) {
        this.people = people;
    }

    /**
     * Checks a username (ignoring case) and password. An unknown username is reported before the
     * password is looked at, as the legacy page does (BHV-003 to BHV-005). No password matches a person
     * who has none (DEV-009, BUG-009).
     */
    public LoginResult login(String username, String password) {
        Person person = people.findByUsername(username).orElse(null);
        if (person == null) {
            return new LoginResult(LoginResult.Outcome.UNKNOWN_USERNAME, null);
        }
        if (person.getPassword() == null || !person.getPassword().equals(password)) {
            return new LoginResult(LoginResult.Outcome.WRONG_PASSWORD, null);
        }
        return new LoginResult(LoginResult.Outcome.LOGGED_IN, person);
    }

    /**
     * The registration checks that go beyond single fields: the username (ignoring case) must be free,
     * and a confirmation, when given, must match the password exactly (BHV-010, BHV-011).
     */
    public Set<RegistrationProblem> registrationProblems(String username, String password, String confirmPassword) {
        Set<RegistrationProblem> problems = EnumSet.noneOf(RegistrationProblem.class);
        if (people.findByUsername(username).isPresent()) {
            problems.add(RegistrationProblem.USERNAME_TAKEN);
        }
        if (confirmPassword != null && !confirmPassword.equals(password)) {
            problems.add(RegistrationProblem.PASSWORDS_DIFFER);
        }
        return problems;
    }

    /** Saves the new person (they get the next id) and returns them, to be logged in. */
    public Person register(Person person) {
        return people.save(person);
    }
}
