package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.application.port.AttachmentStore;
import com.legacytonew.bugzooky.bugs.domain.Attachment;

/**
 * An attachment read from the database (W5.S3, ADR-006): its bytes are fetched from the store the first time
 * they are asked for, so listing bugs reads no file.
 */
class StoredAttachment extends Attachment {

    private final AttachmentStore store;
    private final int bugId;
    private final int position;

    StoredAttachment(AttachmentStore store, int bugId, int position) {
        this.store = store;
        this.bugId = bugId;
        this.position = position;
    }

    /** Whether this is the file already stored at this position on this bug. */
    boolean isStoredAt(int bugId, int position) {
        return this.bugId == bugId && this.position == position;
    }

    @Override
    public byte[] getData() {
        if (super.getData() == null) { // not read yet: stored files always have bytes
            super.setData(store.get(bugId, position).orElseThrow(() -> new IllegalStateException(
                    "The contents of " + getName() + " (file " + position + " of bug " + bugId + ") are missing")));
        }
        return super.getData();
    }
}
