package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.application.port.AttachmentStore;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** One row of the {@code attachment} table, part of its bug's row (W5.S2); its bytes are in the store (W5.S3). */
@Embeddable
public class AttachmentValue {

    private String name;

    private long size;

    @Column(name = "content_type")
    private String contentType;

    protected AttachmentValue() {
    }

    static AttachmentValue of(Attachment attachment) {
        AttachmentValue value = new AttachmentValue();
        value.name = attachment.getName();
        value.size = attachment.getSize();
        value.contentType = attachment.getContentType();
        return value;
    }

    /** The attachment, whose bytes are read from the store when asked for (ADR-006). */
    Attachment toAttachment(AttachmentStore store, int bugId, int position) {
        Attachment attachment = new StoredAttachment(store, bugId, position);
        attachment.setName(name);
        attachment.setSize(size);
        attachment.setContentType(contentType);
        return attachment;
    }
}
