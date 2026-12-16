-- W14.S4, ADR-021: the Java back end's tables (Flyway V1 to V5, as they stand after V5) in D1's SQLite.
-- Types as SQLite keeps them: a time is ISO-8601 text, a flag 0 or 1, a file a BLOB. No foreign keys, as on
-- Java (ADR-015): a deleted component or person stays as a row marked deleted, for the bugs that name it.

CREATE TABLE id_sequence (
    name    TEXT    PRIMARY KEY,
    next_id INTEGER NOT NULL
);

CREATE TABLE component (
    id      INTEGER PRIMARY KEY,
    name    TEXT,
    deleted INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE person (
    id         INTEGER PRIMARY KEY,
    username   TEXT,
    password   TEXT,
    first_name TEXT,
    last_name  TEXT,
    email      TEXT,
    deleted    INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE bug (
    id                INTEGER PRIMARY KEY,
    open_date         TEXT,
    short_description TEXT,
    long_description  TEXT,
    component_id      INTEGER,
    priority          TEXT,
    status            TEXT,
    owner_id          INTEGER,
    due_date          TEXT,
    percent_complete  REAL,
    version           INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE attachment (
    bug_id       INTEGER NOT NULL,
    position     INTEGER NOT NULL,
    name         TEXT,
    size         INTEGER NOT NULL,
    content_type TEXT,
    PRIMARY KEY (bug_id, position)
);

CREATE TABLE attachment_content (
    bug_id   INTEGER NOT NULL,
    position INTEGER NOT NULL,
    data     BLOB,
    PRIMARY KEY (bug_id, position)
);

INSERT INTO id_sequence (name, next_id) VALUES ('component', 0), ('person', 0), ('bug', 0);
