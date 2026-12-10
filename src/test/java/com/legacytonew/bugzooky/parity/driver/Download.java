package com.legacytonew.bugzooky.parity.driver;

import java.util.Arrays;
import java.util.Optional;

/** A downloaded attachment: status, exact bytes, content type, and the file name the browser would use. */
public record Download(int status, byte[] bytes, String contentType, Optional<String> fileName) {

    public Download {
        bytes = bytes.clone();
    }

    @Override
    public byte[] bytes() {
        return bytes.clone();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Download d && status == d.status && Arrays.equals(bytes, d.bytes)
                && contentType.equals(d.contentType) && fileName.equals(d.fileName);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(bytes) + contentType.hashCode() + status;
    }

    @Override
    public String toString() {
        return "Download[" + status + ", " + bytes.length + " bytes, " + contentType + ", " + fileName + "]";
    }
}
