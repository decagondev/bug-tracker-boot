package com.legacytonew.bugzooky.parity.driver;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One submit of the people form: replace existing people's fields (by current username), add new
 * people, delete some (by username). The legacy page has one blank row, so it adds at most one.
 * {@code newPassword} is typed into the blank row's password box where the page has one (DEV-009, W3.S10);
 * the original page has none, so there it is not sent; null types nothing.
 */
public record PeopleEdits(Map<String, PersonRow> change, List<PersonRow> add, Set<String> delete, String newPassword) {

    public PeopleEdits {
        change = Map.copyOf(change);
        add = List.copyOf(add);
        delete = Set.copyOf(delete);
    }

    public static PeopleEdits none() {
        return new PeopleEdits(Map.of(), List.of(), Set.of(), null);
    }

    public PeopleEdits changing(String username, PersonRow to) {
        Map<String, PersonRow> c = new java.util.LinkedHashMap<>(change);
        c.put(username, to);
        return new PeopleEdits(c, add, delete, newPassword);
    }

    public PeopleEdits adding(PersonRow person) {
        List<PersonRow> a = new java.util.ArrayList<>(add);
        a.add(person);
        return new PeopleEdits(change, a, delete, newPassword);
    }

    /** Adds a person, typing this password where the page asks for one. */
    public PeopleEdits adding(PersonRow person, String password) {
        return adding(person).withPassword(password);
    }

    public PeopleEdits withPassword(String password) {
        return new PeopleEdits(change, add, delete, password);
    }

    public PeopleEdits deleting(String username) {
        Set<String> d = new java.util.LinkedHashSet<>(delete);
        d.add(username);
        return new PeopleEdits(change, add, d, newPassword);
    }
}
