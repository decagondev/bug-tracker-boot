package com.legacytonew.bugzooky.web.api;

/**
 * A person as a client sends them to {@code POST /api/v1/people} or {@code PUT …/{id}} (W6.S7). A new person
 * needs a password (DEV-009); a change can't send one, since any logged-in user can administer (BHV-042)
 * and a password change here would let anyone take over an account.
 */
public record PersonInput(String username, String firstName, String lastName, String email, String password) {
}
