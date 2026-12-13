package com.legacytonew.bugzooky.web.api;

import java.util.List;

/**
 * The body of {@code POST /api/v1/people/batch} (W6.S10): the admin page's save, all or nothing (BHV-039).
 * Each row in {@code save} changes the person with its id, or adds one when it has none (a new person needs
 * a password, a change can't send one, as on {@code POST} and {@code PUT /people}); then the people in
 * {@code delete} are deleted.
 */
public record PersonBatchInput(List<PersonChange> save, List<Integer> delete) {

    /** A person to change (with their id) or add (without one). */
    public record PersonChange(Integer id, String username, String firstName, String lastName, String email, String password) {
    }
}
