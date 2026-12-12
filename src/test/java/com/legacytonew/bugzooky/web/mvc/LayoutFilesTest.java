package com.legacytonew.bugzooky.web.mvc;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HexFormat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The layout's files are the original's, byte for byte (BHV-056): each SHA-256 is of the bytes the
 * repository holds, with LF line endings (.gitattributes), which is also what a checkout of
 * {@code baseline/wave-0} serves outside Windows. The parity scenarios compare the served files with
 * these copies, so an edited copy would pass them; this pins the copies themselves (W4.S4).
 */
class LayoutFilesTest {

    @ParameterizedTest
    @CsvSource({
            "bugzooky.css, 26893e074a070744987177a7992b87ebfdfac3d09277c05e8d5757d35fdf22a5",
            "bugzooky.js, 2022f6ea86c92ffc47af7c1de183c05df88f8eec7a64e3cf6918cada290dcc30",
            "bug.png, 9faf5c31346c906eeb102010c09b64ce882d739520031190bbdeed3be1ff2711",
            "trash.png, ec9ba899f5d18b4f0831ab3d5861d5b7085fdeb099d8a8a9f5fdc9073b352097"})
    void theCopyIsTheOriginal(String name, String sha256) throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/static/bugzooky/" + name)) {
            assertThat(in).as(name).isNotNull();
            assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(in.readAllBytes())))
                    .as(name).isEqualTo(sha256);
        }
    }
}
