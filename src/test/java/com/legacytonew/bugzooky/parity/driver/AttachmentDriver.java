package com.legacytonew.bugzooky.parity.driver;

import java.util.List;

/** Attachments on a bug: upload with the form, list on the form, download by index. */
public interface AttachmentDriver extends ParityDriver {

    Outcome attach(int bugId, String fileName, String contentType, byte[] content);

    List<AttachmentInfo> attachments(int bugId);

    Download download(int bugId, int index);
}
