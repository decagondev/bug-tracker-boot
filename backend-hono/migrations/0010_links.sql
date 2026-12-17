-- W21.S4 (ADR-023), as Flyway's V11 on the Java back end: links between bugs. One row a link: bug_id is a
-- duplicate of, blocks, or is related to other_id; each bug sees it from its side.
CREATE TABLE bug_link (
    id       INTEGER PRIMARY KEY,
    bug_id   INTEGER NOT NULL,
    other_id INTEGER NOT NULL,
    kind     TEXT NOT NULL
);
CREATE INDEX bug_link_by_bug ON bug_link (bug_id);
CREATE INDEX bug_link_by_other ON bug_link (other_id);
INSERT INTO id_sequence (name, next_id) VALUES ('link', 0);
