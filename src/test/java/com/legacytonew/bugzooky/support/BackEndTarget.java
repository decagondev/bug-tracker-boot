package com.legacytonew.bugzooky.support;

import java.net.URI;

/**
 * W14.S2, ADR-021: the back end a web test talks to. The embedded Spring Boot app, unless the test checks what
 * any back end must do (the API golden files and contract tests) and a running back end is named with
 * {@code -Dapi.external=http://host:port/examples}: then that one, such as the Hono back end under wrangler or
 * the Java container. The named back end must run with its test-only reset hook, as the tests reset the data.
 */
public final class BackEndTarget {

    /** The system property that names a running back end. */
    public static final String PROPERTY = "api.external";

    private BackEndTarget() {
    }

    static URI choose(String named, boolean checksAnyBackEnd, URI embedded) {
        if (!checksAnyBackEnd || named == null || named.isBlank()) {
            return embedded;
        }
        String address = named.strip().replaceAll("/+$", "");
        if (!address.matches("https?://.+")) {
            throw new IllegalArgumentException(PROPERTY + " must be an http(s) address such as "
                    + "http://localhost:8787/examples, not " + named);
        }
        return URI.create(address);
    }

    /** The back end this run names, if any, for the tests that check any back end. */
    static URI choose(boolean checksAnyBackEnd, URI embedded) {
        return choose(System.getProperty(PROPERTY), checksAnyBackEnd, embedded);
    }
}
