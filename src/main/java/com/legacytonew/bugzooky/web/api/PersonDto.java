package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.people.domain.Person;

/** A person as the API shows them (W6.S2): never their password, not even its hash. */
public record PersonDto(int id, String username, String firstName, String lastName, String email) {

    static PersonDto of(Person person) {
        return new PersonDto(person.getId(), person.getUsername(), person.getFirstName(), person.getLastName(),
                person.getEmail());
    }
}
