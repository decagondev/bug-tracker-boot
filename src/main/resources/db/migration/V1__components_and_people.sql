-- W5.S1 (ADR-015): the components and people the legacy managers kept in memory.
-- Ids follow the legacy managers' idSequence++: from 0, never reused, restarted only by the test reset.
-- id_sequence holds each table's next id; the adapters take one with UPDATE then SELECT in their own
-- transaction, which locks the row, so concurrent saves get distinct ids on H2 and PostgreSQL alike.
CREATE TABLE id_sequence (
    name    VARCHAR(40) PRIMARY KEY,
    next_id INTEGER     NOT NULL
);
INSERT INTO id_sequence (name, next_id) VALUES ('component', 0);
INSERT INTO id_sequence (name, next_id) VALUES ('person', 0);

-- Every column but the id may be null and has no length limit, as the legacy objects allowed.
CREATE TABLE component (
    id   INTEGER PRIMARY KEY,
    name VARCHAR
);

-- No unique username: the app refuses a taken one ignoring case (DEV-030); the table keeps what it is given.
CREATE TABLE person (
    id         INTEGER PRIMARY KEY,
    username   VARCHAR,
    password   VARCHAR,
    first_name VARCHAR,
    last_name  VARCHAR,
    email      VARCHAR
);
