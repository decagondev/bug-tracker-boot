package com.legacytonew.bugzooky.parity.driver;

/** A new account, as the user types it. How many steps the form has is up to the implementation. */
public record Registration(String username, String firstName, String lastName, String password,
                           String confirmPassword) {

    public static Registration of(String username, String firstName, String lastName, String password) {
        return new Registration(username, firstName, lastName, password, password);
    }
}
