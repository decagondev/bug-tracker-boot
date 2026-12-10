package com.legacytonew.bugzooky.parity.oracle;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/**
 * G2 attachment fixtures in {@code src/test/resources/golden/files/}: the files scenarios upload.
 * Each one probes a different edge of upload and download.
 */
public enum AttachmentFixture {

    /** Plain text; its first 30 characters are the edit page's preview. */
    HELLO_TEXT("hello.txt", "text/plain"),
    /** A zero-byte file. */
    EMPTY_TEXT("empty.txt", "text/plain"),
    /** Spaces and accented (ISO-8859-1) characters in the file name, UTF-8 text inside. */
    LATIN1_NAME("my r\u00e9sum\u00e9 \u00fc.txt", "text/plain"),
    /** A name ISO-8859-1 can't represent (check mark, Japanese): the download loses it (BUG-017). */
    NON_LATIN1_NAME("check \u2713 \u65e5\u672c.txt", "text/plain"),
    /** A tiny valid binary image; the preview shows "[Binary File]". */
    PNG_IMAGE("pixel.png", "image/png"),
    /** 300 KB of fixed pseudo-random bytes: catches truncation (the legacy save does a single read()). */
    LARGE_BINARY("large-300k.bin", "application/octet-stream");

    private final String fileName;
    private final String contentType;

    AttachmentFixture(String fileName, String contentType) {
        this.fileName = fileName;
        this.contentType = contentType;
    }

    public String fileName() { return fileName; }

    public String contentType() { return contentType; }

    public byte[] bytes() {
        String resource = "/golden/files/" + fileName;
        try (InputStream in = AttachmentFixture.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing fixture " + resource);
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
