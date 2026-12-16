-- W19.S5 (ADR-022), as Flyway's V8 on the Java back end: a bug's history. Each save that changes a bug is a
-- row of bug_change (who, when), and each field it changed a row of bug_change_field, from what to what as
-- the form shows them; oldest first by id.
CREATE TABLE bug_change (
    id           INTEGER PRIMARY KEY,
    bug_id       INTEGER NOT NULL,
    author_id    INTEGER,
    changed_date TEXT NOT NULL
);
CREATE INDEX bug_change_by_bug ON bug_change (bug_id, id);
CREATE TABLE bug_change_field (
    change_id INTEGER NOT NULL,
    position  INTEGER NOT NULL,
    field     TEXT NOT NULL,
    old_value TEXT,
    new_value TEXT,
    PRIMARY KEY (change_id, position)
);
INSERT INTO id_sequence (name, next_id) VALUES ('change', 0);
