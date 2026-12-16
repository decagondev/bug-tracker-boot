-- A file's bytes in chunks of at most 1 MiB (W16.S4, DEV-046): D1 holds at most 2,000,000 bytes in one value,
-- less than the 2 MB (2,097,152-byte) upload limit both back ends keep, so a file takes one or two rows. An
-- empty file has one empty chunk. The first chunk's first 30 bytes are the form's preview (BHV-028).
CREATE TABLE attachment_chunk (
    bug_id   INTEGER NOT NULL,
    position INTEGER NOT NULL,
    chunk    INTEGER NOT NULL,
    data     BLOB NOT NULL,
    PRIMARY KEY (bug_id, position, chunk)
);
INSERT INTO attachment_chunk (bug_id, position, chunk, data)
    SELECT bug_id, position, 0, coalesce(data, x'') FROM attachment_content;
DROP TABLE attachment_content;
