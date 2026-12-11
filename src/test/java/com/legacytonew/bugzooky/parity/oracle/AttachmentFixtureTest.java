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
 * until a deviation is approved. DEV-012 (W3.S7) changed the download names.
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
    @EnumSource(value = AttachmentFixture.class, names = {"LATIN1_NAME", "NON_LATIN1_NAME"}, mode = EnumSource.Mode.EXCLUDE)
    void plainNamesComeBackAsTheDownloadFilenameAsTheyDid(AttachmentFixture fixture) {
        upload(fixture);

        // The original's form, unchanged for a name of plain ASCII.
        assertThat(web.get("/attachment/0/0").header("Content-Disposition"))
                .hasValue("attachment;filename=\"" + fixture.fileName() + "\"");
    }

    @Test
    void anAccentedNameIsSentPerRfc6266() {
        // DEV-012 (W3.S7): the original sent the name raw, as ISO-8859-1 bytes, which browsers read
        // differently; now an ASCII stand-in plus the exact name in UTF-8.
        upload(AttachmentFixture.LATIN1_NAME);

        assertThat(web.get("/attachment/0/0").header("Content-Disposition")).hasValue(
                "attachment;filename=\"my r_sum_ _.txt\";filename*=UTF-8''my%20r%C3%A9sum%C3%A9%20%C3%BC.txt");
    }

    @Test
    void aNameOutsideLatin1IsStoredAndReachesTheDownload() {
        // BUG-017 / BHV-050, fixed by DEV-012 (W3.S7): Stripes wrote the name unencoded and Tomcat dropped
        // a header it couldn't encode in ISO-8859-1, so the download had no Content-Disposition at all.
        upload(AttachmentFixture.NON_LATIN1_NAME);

        assertThat(attachmentLine().text()).startsWith(AttachmentFixture.NON_LATIN1_NAME.fileName() + " (25 bytes)");
        assertThat(web.get("/attachment/0/0").header("Content-Disposition")).hasValue(
                "attachment;filename=\"check _ __.txt\";filename*=UTF-8''check%20%E2%9C%93%20%E6%97%A5%E6%9C%AC.txt");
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
