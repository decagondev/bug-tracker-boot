package com.legacytonew.bugzooky.parity.driver;

import java.util.Arrays;
import java.util.Optional;

/**
 * A downloaded attachment: status, exact bytes, content type, and the file name the browser would use.
 *
 * @param status the HTTP status, or {@link #CONNECTION_CUT} when the server dropped the connection
 * @param page when the link showed a page instead of a file (e.g. login), which screen
 */
public record Download(int status, byte[] bytes, String contentType, Optional<String> fileName, Optional<Screen> page) {

    /** Status for "no complete response": the server dropped the connection mid-way. */
    public static final int CONNECTION_CUT = 0;

    public Download {
        bytes = bytes.clone();
    }

    public Download(int status, byte[] bytes, String contentType, Optional<String> fileName) {
        this(status, bytes, contentType, fileName, Optional.empty());
    }

    @Override
    public byte[] bytes() {
        return bytes.clone();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Download d && status == d.status && Arrays.equals(bytes, d.bytes)
                && contentType.equals(d.contentType) && fileName.equals(d.fileName) && page.equals(d.page);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(bytes) + contentType.hashCode() + status;
    }

    @Override
    public String toString() {
        return "Download[" + status + ", " + bytes.length + " bytes, " + contentType + ", " + fileName
                + page.map(p -> ", showed " + p).orElse("") + "]";
    }
}
