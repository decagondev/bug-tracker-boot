package com.legacytonew.bugzooky.parity.oracle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import org.junit.jupiter.api.Test;

/**
 * Every legacy page has a "view other source files" menu listing /WEB-INF/src. It must list exactly
 * what baseline/wave-0 lists (golden/source-viewer-files.txt), so classes we add during the migration
 * never change the legacy pages (BUG-018).
 */
class SourceViewerMenuTest extends BugzookyWebTest {

    @Test
    void menuListsExactlyTheBaselineFiles() throws IOException {
        List<String> shown = web.get("/bugzooky/Login.action").doc().select("option").stream()
                .map(o -> o.text())
                .filter(t -> t.startsWith("/WEB-INF/src/"))
                .map(t -> t.substring("/WEB-INF/src/".length()))
                .sorted()
                .collect(Collectors.toList());

        assertThat(shown).containsExactlyElementsOf(golden());
    }

    private static List<String> golden() throws IOException {
        try (InputStream in = SourceViewerMenuTest.class.getResourceAsStream("/golden/source-viewer-files.txt")) {
            return Arrays.stream(new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R"))
                    .map(String::strip).filter(s -> !s.isEmpty()).sorted().collect(Collectors.toList());
        }
    }
}
