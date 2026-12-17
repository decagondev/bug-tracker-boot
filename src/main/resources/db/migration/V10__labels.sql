-- W21.S1 (ADR-023): labels, free text anyone adds. Each name once whatever its case: name_key is the name in
-- lower case, made in code alike on both back ends. A bug's labels are rows of their own.
CREATE TABLE label (
    id       INTEGER PRIMARY KEY,
    name     VARCHAR(40) NOT NULL,
    name_key VARCHAR(40) NOT NULL UNIQUE
);
CREATE TABLE bug_label (
    bug_id   INTEGER NOT NULL,
    label_id INTEGER NOT NULL,
    PRIMARY KEY (bug_id, label_id)
);
CREATE INDEX bug_label_by_label ON bug_label (label_id);
INSERT INTO id_sequence (name, next_id) VALUES ('label', 0);
