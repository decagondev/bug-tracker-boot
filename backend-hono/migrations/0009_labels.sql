-- W21.S1 (ADR-023), as Flyway's V10 on the Java back end: labels, free text anyone adds, each name once whatever
-- its case (name_key, the name in lower case, made in code); a bug's labels are rows of their own.
CREATE TABLE label (
    id       INTEGER PRIMARY KEY,
    name     TEXT NOT NULL,
    name_key TEXT NOT NULL UNIQUE
);
CREATE TABLE bug_label (
    bug_id   INTEGER NOT NULL,
    label_id INTEGER NOT NULL,
    PRIMARY KEY (bug_id, label_id)
);
CREATE INDEX bug_label_by_label ON bug_label (label_id);
INSERT INTO id_sequence (name, next_id) VALUES ('label', 0);
