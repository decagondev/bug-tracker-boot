package com.legacytonew.bugzooky.people.domain;

import java.util.Objects;

/**
 * Someone who can log in and own bugs. The password is plain text, as in the legacy app (RISK-001);
 * hashing arrives with DEV-005 in W4.S5.
 */
public class Person {

    private Integer id;
    private String username;
    private String password;
    private String firstName;
    private String lastName;
    private String email;

    public Person() {
    }

    public Person(String username, String password, String firstName, String lastName, String email) {
        this.username = username;
        this.password = password;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
    }

    public Integer getId() { return id; }

    public void setId(Integer id) { this.id = id; }

    public String getUsername() { return username; }

    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }

    public void setPassword(String password) { this.password = password; }

    public String getFirstName() { return firstName; }

    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getLastName() { return lastName; }

    public void setLastName(String lastName) { this.lastName = lastName; }

    public String getEmail() { return email; }

    public void setEmail(String email) { this.email = email; }

    /** Same id, or the same object while unsaved. */
    @Override
    public boolean equals(Object o) {
        return o == this || (o instanceof Person other && id != null && Objects.equals(id, other.id));
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : id;
    }

    /** No password here: toString ends up in logs. */
    @Override
    public String toString() {
        return "Person " + id + " '" + username + "'";
    }
}
