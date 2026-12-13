package com.legacytonew.bugzooky.web.api;

/**
 * What a client sends to {@code POST /api/v1/auth/register} (W6.S8): the registration pages' two steps in
 * one, with their rules (BHV-009 to BHV-011).
 */
public record RegistrationInput(String username, String firstName, String lastName, String password,
        String confirmPassword) {
}
