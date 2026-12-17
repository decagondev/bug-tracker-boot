package com.legacytonew.bugzooky.bugs.domain;

import java.util.Locale;

/**
 * A label (W21.S1, ADR-023): free text anyone adds to a bug. A name is one label whatever its case; {@link
 * #key()} is how names compare, lower case by Unicode's rules, as the Hono back end makes it.
 */
public record Label(int id, String name) {

    public String key() {
        return keyOf(name);
    }

    public static String keyOf(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
