package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.parity.oracle.AttachmentFixture;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Attachment downloads (W3.S7). Each test failed on the Stripes download first.
 */
class DownloadRegressionTest extends BugzookyWebTest {

    @BeforeEach
    void login() {
        loginAsScooby();
    }

    private void upload(int bug, String name, String type, byte[] data) {
        Page saved = web.get("/bugzooky/SingleBug.action?bug=" + bug).formFor("SingleBug.action")
                .file("newAttachment", name, type, data)
                .submit("save");
        assertThat(saved.status()).as(saved.toString()).isEqualTo(302);
    }

    @Test
    void BUG039_anHtmlFileWhoseNameIsNotLatin1DownloadsInsteadOfOpeningAsAPage() {
        // Without Content-Disposition the browser showed the file as a page of the app, scripts and all.
        upload(2, "page \u2713.html", "text/html",
                "<script>document.title='ran'</script>".getBytes(StandardCharsets.UTF_8));

        Page download = web.get("/attachment/2/0");

        assertThat(download.status()).isEqualTo(200);
        assertThat(download.header("Content-Disposition")).hasValueSatisfying(
                value -> assertThat(value).startsWith("attachment;"));
    }

    @Test
    void BUG017_aNameOutsideLatin1ReachesTheBrowser() {
        AttachmentFixture f = AttachmentFixture.NON_LATIN1_NAME;
        upload(2, f.fileName(), f.contentType(), f.bytes());

        assertThat(web.get("/attachment/2/0").header("Content-Disposition")).hasValue(
                "attachment;filename=\"check _ __.txt\";filename*=UTF-8''check%20%E2%9C%93%20%E6%97%A5%E6%9C%AC.txt");
    }

    @ParameterizedTest
    @ValueSource(strings = {"2/0", "2/1", "2/-1", "999/0", "2", "2/"})
    void RISK005_anAddressWithNoAttachmentIsNotFoundNotAServerError(String address) {
        Page download = web.get("/attachment/" + address);

        assertThat(download.status()).as(download.toString()).isEqualTo(404);
        assertThat(download.body()).doesNotContain("Exception");
    }

    @Test
    void RISK005_pastTheLastAttachmentIsNotFound() {
        upload(2, "one.txt", "text/plain", "one".getBytes(StandardCharsets.UTF_8));

        assertThat(web.get("/attachment/2/0").status()).isEqualTo(200);
        assertThat(web.get("/attachment/2/1").status()).isEqualTo(404);
    }
}
