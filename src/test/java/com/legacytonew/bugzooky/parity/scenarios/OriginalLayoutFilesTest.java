package com.legacytonew.bugzooky.parity.scenarios;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * BUG-057: the original's stylesheet, script and images are kept among the test resources, byte for
 * byte, because the differential run compares what the original serves with them (BHV-056). That run
 * is weekly and takes half an hour; this fails in every build if a copy is deleted or changed. The
 * text files are checked up to their line endings, which are the checkout's.
 */
class OriginalLayoutFilesTest {

    @ParameterizedTest
    @CsvSource({
        "bug.png, 9faf5c31346c906eeb102010c09b64ce882d739520031190bbdeed3be1ff2711",
        "trash.png, ec9ba899f5d18b4f0831ab3d5861d5b7085fdeb099d8a8a9f5fdc9073b352097",
        "bugzooky.css, 26893e074a070744987177a7992b87ebfdfac3d09277c05e8d5757d35fdf22a5",
        "bugzooky.js, 2022f6ea86c92ffc47af7c1de183c05df88f8eec7a64e3cf6918cada290dcc30"})
    void theOriginalsFileIsKeptUnchanged(String name, String sha256) throws Exception {
        try (InputStream file = getClass().getResourceAsStream("/original/bugzooky/" + name)) {
            assertThat(file).as("original/bugzooky/%s among the test resources", name).isNotNull();
            byte[] bytes = file.readAllBytes();
            if (!name.endsWith(".png")) {
                bytes = new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1).replace("\r\n", "\n")
                        .getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
            }
            assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))).as(name).isEqualTo(sha256);
        }
    }
}
