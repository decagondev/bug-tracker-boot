package com.legacytonew.bugzooky.people.adapter.jpa;

import com.legacytonew.bugzooky.people.domain.Person;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A row of the {@code person} table (W5.S1); the domain's {@link Person} stays free of JPA. */
@Entity
@Table(name = "person")
public class PersonRow {

    @Id
    private Integer id;

    private String username;

    private String password;

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    private String email;

    protected PersonRow() {
    }

    static PersonRow of(Person person) {
        PersonRow row = new PersonRow();
        row.id = person.getId();
        row.username = person.getUsername();
        row.password = person.getPassword();
        row.firstName = person.getFirstName();
        row.lastName = person.getLastName();
        row.email = person.getEmail();
        return row;
    }

    Person toPerson() {
        Person person = new Person(username, password, firstName, lastName, email);
        person.setId(id);
        return person;
    }
}
