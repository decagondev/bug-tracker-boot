-- W22.S1 (ADR-024): who chose to watch a bug, or to stop. Who watches it otherwise is worked out from the bug.
CREATE TABLE bug_watch (
    bug_id    INTEGER NOT NULL,
    person_id INTEGER NOT NULL,
    watching  BOOLEAN NOT NULL,
    PRIMARY KEY (bug_id, person_id)
);
