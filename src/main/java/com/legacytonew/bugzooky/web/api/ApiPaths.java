package com.legacytonew.bugzooky.web.api;

/** Where the REST API lives (W6.S1): every resource under one versioned base, its contract beside it. */
public final class ApiPaths {

    /** The base of every API address; a breaking change gets a new version, not a changed v1. */
    public static final String BASE = "/api/v1";

    /** The OpenAPI 3 contract (springdoc), public like any API documentation. */
    public static final String OPENAPI = BASE + "/openapi.json";

    private ApiPaths() {
    }
}
