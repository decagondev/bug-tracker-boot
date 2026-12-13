package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.domain.Attachment;

/**
 * An attachment as the API lists it (W6.S3): its position on the bug, not its bytes, and since W6.S10 the
 * preview the bug form shows (the first 30 bytes of a text file, or "[Binary File]"; BHV-028).
 */
public record AttachmentDto(int index, String name, long size, String contentType, String preview) {

    static AttachmentDto of(int index, Attachment attachment) {
        return new AttachmentDto(index, attachment.getName(), attachment.getSize(), attachment.getContentType(),
                attachment.getPreview());
    }
}
