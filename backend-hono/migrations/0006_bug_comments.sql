-- W19.S3 (ADR-022), as Flyway's V7 on the Java back end: comments on a bug, each a row of its own, oldest
-- first by id, naming its author by id as a bug names its owner.
CREATE TABLE bug_comment (
    id           INTEGER PRIMARY KEY,
    bug_id       INTEGER NOT NULL,
    author_id    INTEGER,
    created_date TEXT NOT NULL,
    text         TEXT NOT NULL
);
CREATE INDEX bug_comment_by_bug ON bug_comment (bug_id, id);
INSERT INTO id_sequence (name, next_id) VALUES ('comment', 0);
