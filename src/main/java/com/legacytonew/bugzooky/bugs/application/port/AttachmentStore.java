package com.legacytonew.bugzooky.bugs.application.port;

import java.util.Optional;

/**
 * Where an attachment's bytes are kept (W5.S3, ADR-006), apart from its name, size and type, so a bug can be
 * read without its files. A file is named by its bug and its position on the bug; files are only added,
 * never changed or removed one by one, as in the legacy app.
 */
public interface AttachmentStore {

    /** Keeps the bytes of the file at this position on this bug, which has none yet. */
    void put(int bugId, int position, byte[] data);

    /** The bytes of the file at this position on this bug; none only if the store lost them. */
    Optional<byte[]> get(int bugId, int position);

    /** Forgets every file: the test reset only (GR-12). */
    void deleteAll();
}
