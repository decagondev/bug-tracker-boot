-- W15.S1, ADR-021: logins. The Java back end keeps them in the servlet session, in memory; a Worker keeps
-- nothing between requests, so the Hono one keeps them here. `id` is the JSESSIONID cookie's random value;
-- `expires_at` is milliseconds since 1970, thirty minutes on from the last request, as Java's default.
CREATE TABLE session (
    id         TEXT    PRIMARY KEY,
    person_id  INTEGER NOT NULL,
    expires_at INTEGER NOT NULL
);
