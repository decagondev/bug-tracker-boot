package com.legacytonew.bugzooky.bugs.domain;

/** A file attached to a bug, kept in memory with the bug (storage port: W5.S3). */
public class Attachment {

    private String name;
    private long size;
    private byte[] data;
    private String contentType;

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public long getSize() { return size; }

    public void setSize(long size) { this.size = size; }

    public byte[] getData() { return data; }

    public void setData(byte[] data) { this.data = data; }

    public String getContentType() { return contentType; }

    public void setContentType(String contentType) { this.contentType = contentType; }

    /**
     * What the bug form shows for the file: the first 30 bytes of a text file (decoded in the
     * platform charset), or "[Binary File]". Exactly the legacy rule, including its failure when the
     * content type or a text file's data is missing; uploads always set both.
     */
    public String getPreview() {
        if (contentType.startsWith("text")) {
            return new String(data, 0, Math.min(data.length, 30));
        }
        return "[Binary File]";
    }
}
