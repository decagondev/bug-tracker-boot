-- W5.S3 (ADR-006): an attachment's bytes move to their own table, so the bug list and the bug form read
-- only names, sizes and types, and the bytes are read when a file is shown or downloaded. They stay in
-- the database, which keeps them in the same transaction and backup as their bug.
CREATE TABLE attachment_content (
    bug_id   INTEGER NOT NULL,
    position INTEGER NOT NULL,
    data     BYTEA,
    PRIMARY KEY (bug_id, position)
);

INSERT INTO attachment_content (bug_id, position, data) SELECT bug_id, position, data FROM attachment;

ALTER TABLE attachment DROP COLUMN data;
