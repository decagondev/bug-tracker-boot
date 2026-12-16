-- W19.S3 (ADR-022): comments on a bug, each a row of its own, oldest first by id. A comment names its author
-- by id, as a bug names its owner; no foreign keys, as the other tables keep none (ADR-015).
CREATE TABLE bug_comment (
    id           INTEGER PRIMARY KEY,
    bug_id       INTEGER NOT NULL,
    author_id    INTEGER,
    created_date TIMESTAMP NOT NULL,
    text         VARCHAR(4000) NOT NULL
);
CREATE INDEX bug_comment_by_bug ON bug_comment (bug_id, id);
INSERT INTO id_sequence (name, next_id) VALUES ('comment', 0);
