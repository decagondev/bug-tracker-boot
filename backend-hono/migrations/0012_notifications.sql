-- W22.S2 (ADR-024), as Flyway's V13 on the Java back end: a change or a comment on a bug, for one person who
-- watches it.
CREATE TABLE notification (
    id           INTEGER PRIMARY KEY,
    person_id    INTEGER NOT NULL,
    bug_id       INTEGER NOT NULL,
    kind         TEXT NOT NULL,
    actor_id     INTEGER,
    created_date TEXT NOT NULL,
    is_read      INTEGER NOT NULL
);
CREATE INDEX notification_by_person ON notification (person_id);
INSERT INTO id_sequence (name, next_id) VALUES ('notification', 0);
