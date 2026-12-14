package com.legacytonew.bugzooky.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The deployable docs site ({@code scripts/BuildDocsSite.java}): every doc the site reads is baked
 * into content.js exactly, every screenshot is copied, and every script and stylesheet URL carries
 * a hash of its contents (BUG-014: never a stale cached copy).
 */
class DocsSiteBuildTest {

    private static final Map<String, String> SOURCES = Map.of("prd", "PRD.md", "devlog", "devlog.md",
            "bugs", "bugs-and-mitigations.md", "guide", "README.md", "parity", "parity-matrix.md",
            "strategy", "quality-strategy.md", "gallery", "gallery.md", "scorecards", "parity/scorecards.md",
            "design", "design.md");

    @TempDir
    static Path out;

    @BeforeAll
    static void build() throws Exception {
        Process p = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"),
                Path.of("scripts", "BuildDocsSite.java").toAbsolutePath().toString(), out.toString())
                .redirectErrorStream(true).start();
        String log = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(p.waitFor()).as(log).isZero();
    }

    @Test
    void everyDocIsBakedInExactly() throws Exception {
        String js = Files.readString(out.resolve("content.js"), StandardCharsets.UTF_8);
        ObjectMapper json = new ObjectMapper();
        for (Map.Entry<String, String> e : SOURCES.entrySet()) {
            Matcher m = Pattern.compile("^  " + e.getKey() + ": (\".*\"),$", Pattern.MULTILINE).matcher(js);
            assertThat(m.find()).as(e.getKey()).isTrue();
            assertThat(json.readValue(m.group(1), String.class)).as(e.getValue())
                    .isEqualTo(Files.readString(Path.of("docs", e.getValue()), StandardCharsets.UTF_8).replace("\r", ""));
        }
        String app = Files.readString(Path.of("docs", "site", "assets", "app.js"), StandardCharsets.UTF_8);
        SOURCES.forEach((key, file) -> assertThat(app).as("app.js SOURCES").contains(key + ": '../" + file + "'"));
    }

    @Test
    void everyAssetUrlCarriesItsContentHash() throws Exception {
        String html = Files.readString(out.resolve("index.html"), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("(assets/[\\w.-]+|content\\.js)\\?v=([^\"]*)\"").matcher(html);
        int count = 0;
        while (m.find()) {
            count++;
            assertThat(m.group(2)).as(m.group(1)).isEqualTo(hash(Files.readAllBytes(out.resolve(m.group(1)))));
        }
        assertThat(count).as("style.css, content.js, markdown.js, app.js").isEqualTo(4);
    }

    /** Since the move to GitHub (after W6.S4): the site links the code, its issues and its board. */
    @Test
    void theSiteLinksTheRepositoryIssuesAndBoard() throws Exception {
        String repo = "https://github.com/decagondev/bug-tracker-boot";
        String html = Files.readString(out.resolve("index.html"), StandardCharsets.UTF_8);
        String app = Files.readString(out.resolve("assets").resolve("app.js"), StandardCharsets.UTF_8);

        assertThat(html).as("header and footer").contains("class=\"repo-link\" href=\"" + repo + "\"")
                .contains("<a href=\"" + repo + "\"");
        assertThat(app).as("home page links").contains("code: '" + repo + "'").contains("issues: '" + repo + "/issues'")
                .contains("board: 'https://github.com/users/decagondev/projects/14'").contains("REPO.board");
    }

    @Test
    void everyScreenshotIsCopied() throws Exception {
        try (var shots = Files.list(Path.of("docs", "gallery"))) {
            shots.forEach(shot -> assertThat(out.resolve("gallery").resolve(shot.getFileName())).exists());
        }
    }

    @Test
    void everyDesignMockUpIsCopied() throws Exception {
        try (var pages = Files.list(Path.of("docs", "design", "mockups"))) {
            pages.forEach(page -> assertThat(out.resolve("design").resolve("mockups").resolve(page.getFileName())).exists());
        }
    }

    private static String hash(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).substring(0, 10);
    }
}
