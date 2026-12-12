package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.domain.Attachment;

/** An attachment as the API lists it (W6.S3): its position on the bug, not its bytes. */
public record AttachmentDto(int index, String name, long size, String contentType) {

    static AttachmentDto of(int index, Attachment attachment) {
        return new AttachmentDto(index, attachment.getName(), attachment.getSize(), attachment.getContentType());
    }
}
