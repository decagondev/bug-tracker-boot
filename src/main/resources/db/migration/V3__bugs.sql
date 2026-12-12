-- W5.S2 (ADR-015): the bugs, which name their component and owner by id, and their attachments.
-- No foreign keys: the legacy app kept no integrity between them, and a bug keeps naming a deleted
-- component or owner (BHV-040, settled in W5.S6). Where an attachment's contents live is ADR-006 (W5.S3).
INSERT INTO id_sequence (name, next_id) VALUES ('bug', 0);

CREATE TABLE bug (
    id                INTEGER PRIMARY KEY,
    open_date         TIMESTAMP,
    short_description VARCHAR,
    long_description  VARCHAR,
    component_id      INTEGER,
    priority          VARCHAR(20),
    status            VARCHAR(20),
    owner_id          INTEGER,
    due_date          TIMESTAMP,
    percent_complete  REAL
);

-- In the order they were added (position from 0).
CREATE TABLE attachment (
    bug_id       INTEGER NOT NULL,
    position     INTEGER NOT NULL,
    name         VARCHAR,
    size         BIGINT  NOT NULL,
    content_type VARCHAR,
    data         BYTEA,
    PRIMARY KEY (bug_id, position)
);
