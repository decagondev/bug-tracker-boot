package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.domain.Attachment;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** One row of the {@code attachment} table, part of its bug's row (W5.S2). */
@Embeddable
public class AttachmentValue {

    private String name;

    private long size;

    @Column(name = "content_type")
    private String contentType;

    private byte[] data;

    protected AttachmentValue() {
    }

    static AttachmentValue of(Attachment attachment) {
        AttachmentValue value = new AttachmentValue();
        value.name = attachment.getName();
        value.size = attachment.getSize();
        value.contentType = attachment.getContentType();
        value.data = attachment.getData();
        return value;
    }

    Attachment toAttachment() {
        Attachment attachment = new Attachment();
        attachment.setName(name);
        attachment.setSize(size);
        attachment.setContentType(contentType);
        attachment.setData(data);
        return attachment;
    }
}
