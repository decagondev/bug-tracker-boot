package com.legacytonew.bugzooky.parity.oracle;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Characterizes how the legacy app stores and serves each attachment fixture: upload through the real
 * edit form (multipart), then download from {@code /attachment/{bug}/{index}} (BHV-028, BHV-030, BHV-050).
 * These tests record what the legacy app <em>does</em>, defects included, so later waves are held to it
 * until a deviation is approved.
 */
class AttachmentFixtureTest extends BugzookyWebTest {

    @ParameterizedTest
    @EnumSource(AttachmentFixture.class)
    void uploadedFileDownloadsByteForByte(AttachmentFixture fixture) {
        upload(fixture);

        Page download = web.get("/attachment/0/0");
        assertThat(download.status()).as(download.toString()).isEqualTo(200);
        assertThat(download.bytes()).as("bytes").isEqualTo(fixture.bytes());
        // BHV-030: the original content type, with ";charset=UTF-8" appended even for binary types.
        assertThat(download.header("Content-Type")).hasValue(fixture.contentType() + ";charset=UTF-8");
    }

    @ParameterizedTest
    @EnumSource(value = AttachmentFixture.class, names = "NON_LATIN1_NAME", mode = EnumSource.Mode.EXCLUDE)
    void namesComeBackAsTheDownloadFilename(AttachmentFixture fixture) {
        upload(fixture);

        // No RFC 6266 filename*= form: the name is sent raw, as ISO-8859-1 bytes for accented names.
        assertThat(web.get("/attachment/0/0").header("Content-Disposition"))
                .hasValue("attachment;filename=\"" + fixture.fileName() + "\"");
    }

    @Test
    void aNameOutsideLatin1IsStoredButTheDownloadLosesItsFilename() {
        // BUG-017 / BHV-050 (legacy defect, preserved until a deviation is approved): the name is kept
        // and shown correctly, but Stripes writes it unencoded and Tomcat drops a header it can't encode
        // in ISO-8859-1, so the download has no Content-Disposition and the browser can't name the file.
        upload(AttachmentFixture.NON_LATIN1_NAME);

        assertThat(attachmentLine().text()).startsWith(AttachmentFixture.NON_LATIN1_NAME.fileName() + " (25 bytes)");
        assertThat(web.get("/attachment/0/0").header("Content-Disposition")).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(AttachmentFixture.class)
    void editPageListsNameSizeAndPreview(AttachmentFixture fixture) {
        upload(fixture);
        byte[] data = fixture.bytes();

        String line = attachmentLine().text();
        // The preview is the first 30 bytes as text (a newline in it renders as a space), then "...".
        String preview = fixture.contentType().startsWith("text")
                ? new String(data, 0, Math.min(30, data.length), StandardCharsets.UTF_8)
                : "[Binary File]";
        assertThat(line).contains(fixture.fileName() + " (" + data.length + " bytes)");
        assertThat(line).contains((preview + "...").replaceAll("\\s+", " ").strip());
    }

    private void upload(AttachmentFixture fixture) {
        loginAsScooby();
        Page saved = web.get("/bugzooky/SingleBug.action?bug=0").formFor("SingleBug.action")
                .file("newAttachment", fixture.fileName(), fixture.contentType(), fixture.bytes())
                .submit("save");
        assertThat(saved.status()).as(saved.toString()).isEqualTo(302);
    }

    /** The edit page's attachment cell: "name (size bytes) - preview...". */
    private Element attachmentLine() {
        Page edit = web.get("/bugzooky/SingleBug.action?bug=0");
        Element link = edit.doc().selectFirst("a[href$=/attachment/0/0]");
        assertThat(link).as("download link on the edit page").isNotNull();
        return link.parent();
    }
}
