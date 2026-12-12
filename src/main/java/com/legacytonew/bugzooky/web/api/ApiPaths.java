package com.legacytonew.bugzooky.web.api;

/** Where the REST API lives (W6.S1): every resource under one versioned base, its contract beside it. */
public final class ApiPaths {

    /** The base of every API address; a breaking change gets a new version, not a changed v1. */
    public static final String BASE = "/api/v1";

    /** The OpenAPI 3 contract (springdoc), public like any API documentation. */
    public static final String OPENAPI = BASE + "/openapi.json";

    /**
     * Swagger UI over the contract (W6.S3 follow-up), public like the contract; it sends you on to springdoc's
     * page under {@code /swagger-ui/}. Not under {@link #BASE}: the UI isn't part of the versioned API, and
     * every other address there is the API's 404 problem.
     */
    public static final String DOCS = "/api-docs";

    /** Swagger UI's page, where {@link #DOCS} leads. */
    public static final String DOCS_PAGE = "/swagger-ui/index.html";

    private ApiPaths() {
    }
}
