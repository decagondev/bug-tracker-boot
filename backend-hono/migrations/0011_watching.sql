-- W22.S1 (ADR-024), as Flyway's V12 on the Java back end: who chose to watch a bug, or to stop. Who watches it
-- otherwise is worked out from the bug.
CREATE TABLE bug_watch (
    bug_id    INTEGER NOT NULL,
    person_id INTEGER NOT NULL,
    watching  INTEGER NOT NULL,
    PRIMARY KEY (bug_id, person_id)
);
