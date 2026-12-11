package com.legacytonew.bugzooky.web.mvc.bugs;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.parity.oracle.AttachmentFixture;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The Spring download (W3.S7, {@link AttachmentController}): what the original sent, with a 404 for an
 * address that names no attachment (DEV-002) and every file name reaching the browser (DEV-012). Each
 * expectation for an address was probed on the Stripes download first.
 */
class AttachmentDownloadTest extends BugzookyWebTest {

    private void upload(int bug, String name, String type, byte[] data) {
        Page saved = web.get("/bugzooky/SingleBug.action?bug=" + bug).formFor("SingleBug.action")
                .file("newAttachment", name, type, data)
                .submit("save");
        assertThat(saved.status()).as(saved.toString()).isEqualTo(302);
    }

    private void uploadHello() {
        loginAsScooby();
        AttachmentFixture f = AttachmentFixture.HELLO_TEXT;
        upload(1, f.fileName(), f.contentType(), f.bytes());
    }

    @ParameterizedTest
    @EnumSource(AttachmentFixture.class)
    void eachFixtureDownloadsAsTheOriginalSentIt(AttachmentFixture f) {
        loginAsScooby();
        upload(1, f.fileName(), f.contentType(), f.bytes());

        Page download = web.get("/attachment/1/0");

        assertThat(download.status()).isEqualTo(200);
        assertThat(download.bytes()).isEqualTo(f.bytes());
        assertThat(download.header("Content-Type")).hasValue(f.contentType() + ";charset=UTF-8");
        assertThat(download.header("Content-Length")).hasValue(String.valueOf(f.bytes().length));
        assertThat(download.header("Content-Language")).hasValue(Locale.getDefault().toLanguageTag());
    }

    @Test
    void aPlainNameIsSentAsTheOriginalSentIt() {
        uploadHello();

        assertThat(web.get("/attachment/1/0").header("Content-Disposition")).hasValue("attachment;filename=\"hello.txt\"");
    }

    @Test
    void anAccentedNameIsSentWithAnAsciiStandInAndExactly() {
        // The original sent it as raw ISO-8859-1 bytes, which browsers read differently.
        loginAsScooby();
        AttachmentFixture f = AttachmentFixture.LATIN1_NAME;
        upload(1, f.fileName(), f.contentType(), f.bytes());

        assertThat(web.get("/attachment/1/0").header("Content-Disposition")).hasValue(
                "attachment;filename=\"my r_sum_ _.txt\";filename*=UTF-8''my%20r%C3%A9sum%C3%A9%20%C3%BC.txt");
    }

    @Test
    void aContentTypeWithItsOwnCharsetKeepsIt() {
        loginAsScooby();
        upload(1, "latin.txt", "text/plain;charset=ISO-8859-1", "abc".getBytes(StandardCharsets.ISO_8859_1));

        assertThat(web.get("/attachment/1/0").header("Content-Type")).hasValue("text/plain;charset=ISO-8859-1");
    }

    @Test
    void theSecondFileIsAtPositionOne() {
        uploadHello();
        upload(1, "two.txt", "text/plain", "two".getBytes(StandardCharsets.UTF_8));

        assertThat(web.get("/attachment/1/1").body()).isEqualTo("two");
        assertThat(web.get("/attachment/1/2").status()).isEqualTo(404);
    }

    @Test
    void aHeadRequestHasTheHeadersAndNoBody() {
        uploadHello();

        Page head = web.send("HEAD", "/attachment/1/0");

        assertThat(head.status()).isEqualTo(200);
        assertThat(head.header("Content-Disposition")).hasValue("attachment;filename=\"hello.txt\"");
        assertThat(head.bytes()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"+1/0", "1/%200", "%201/0", "01/00", "1/-0", "%31/0", "1/0?x=1", "1/00000000000"})
    void spellingsTheOriginalAcceptedStillDownload(String address) {
        uploadHello();

        Page download = web.get("/attachment/" + address);

        assertThat(download.status()).as(address).isEqualTo(200);
        assertThat(download.bytes()).isEqualTo(AttachmentFixture.HELLO_TEXT.bytes());
    }

    @ParameterizedTest
    @CsvSource({
        "abc/0,     the original showed Stripes' error report with HTTP 200",
        "1/x,       the same",
        "1/0/extra, the same",
        "1/+0,      the same",
        "1/0.0,     the same",
        "1.0/0,     the same",
        "0x1/0,     the same",
        "1/2147483648, the same",
        "1/99999999999999999999, the same",
        "1/1,       past the last: a 500",
        "1/-1,      a 500",
        "1/1%2C0,   read as 10: a 500",
        "0/0,       a bug with no attachments: a 500",
        "999/0,     no such bug: a 500",
        "1,         no position: a 500",
    })
    void anAddressThatNamesNoAttachmentIsNotFound(String address, String before) {
        uploadHello();

        Page download = web.get("/attachment/" + address);

        assertThat(download.status()).as(address + " (" + before + ")").isEqualTo(404);
        // Spring's error body may say "inline" (its guard against reflected downloads); never a file.
        assertThat(download.header("Content-Disposition").orElse("")).doesNotStartWith("attachment");
        assertThat(download.body()).doesNotContain("Exception").doesNotContain("Stripes");
    }

    @Test
    void aDownloadNeedsALogin() {
        Page download = web.get("/attachment/0/0?x=1");

        assertThat(download.status()).isEqualTo(302);
        assertThat(download.location()).hasValueSatisfying(to -> assertThat(to)
                .contains("/bugzooky/Login.action").endsWith("?targetUrl=%2Fattachment%2F0%2F0%3Fx%3D1"));
        // Stripes' filter declared the server's language on every response it saw (BHV-049).
        assertThat(download.header("Content-Language")).hasValue(Locale.getDefault().toLanguageTag());
    }

    @Test
    void aPostIsNotAllowed() {
        // The original refused it as a form without _sourcePage (400); no page posts here.
        uploadHello();

        assertThat(web.post("/attachment/1/0").status()).isEqualTo(405);
    }
}
