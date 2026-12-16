package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W6.S6: {@code POST /api/v1/bugs/{id}/attachments} adds a file to a bug (multipart, part {@code file}) and
 * {@code GET /api/v1/bugs/{id}/attachments/{index}} downloads it: the exact bytes, its content type, and a
 * name that always survives and always downloads rather than shows (DEV-012). Adding a file changes no
 * other field of the bug.
 */
class AttachmentsApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String BUG = ApiPaths.BASE + "/bugs/1";

    private static JsonNode json(Page page) {
        return JSON.readTree(page.body());
    }

    private static void assertProblem(Page page, int status) {
        assertThat(page.status()).as(page.body()).isEqualTo(status);
        assertThat(page.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
    }

    private Page upload(String name, String type, byte[] data) {
        return web.upload(BUG + "/attachments", "file", name, type, data, true);
    }

    @Test
    void anUploadedFileIsAddedToTheBugAndDownloadsExactly() {
        loginAsScooby();
        JsonNode before = json(web.get(BUG));

        Page added = upload("log.txt", "text/plain", "hello, bugs".getBytes(StandardCharsets.UTF_8));

        assertThat(added.status()).as(added.body()).isEqualTo(201);
        assertThat(added.location()).hasValue("/examples" + BUG + "/attachments/0");
        JsonNode attachment = json(added);
        assertThat(attachment.get("index").asInt()).isZero();
        assertThat(attachment.get("name").asString()).isEqualTo("log.txt");
        assertThat(attachment.get("size").asLong()).isEqualTo(11);
        assertThat(attachment.get("contentType").asString()).isEqualTo("text/plain");
        JsonNode after = json(web.get(BUG));
        assertThat(after.get("attachments").size()).isEqualTo(1);
        assertThat(after.get("attachments").get(0).get("name").asString()).isEqualTo("log.txt");
        assertThat(after.get("shortDescription")).isEqualTo(before.get("shortDescription"));
        assertThat(after.get("status")).isEqualTo(before.get("status"));
        assertThat(after.get("openDate")).isEqualTo(before.get("openDate"));

        Page download = web.get(BUG + "/attachments/0");
        assertThat(download.status()).isEqualTo(200);
        assertThat(download.bytes()).isEqualTo("hello, bugs".getBytes(StandardCharsets.UTF_8));
        assertThat(download.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("text/plain"));
        assertThat(download.header("Content-Disposition")).hasValue("attachment;filename=\"log.txt\"");
        assertThat(download.header("X-Content-Type-Options")).hasValue("nosniff");

        assertThat(upload("second.txt", "text/plain", new byte[] {'2'}).location())
                .hasValue("/examples" + BUG + "/attachments/1");
    }

    /** W6.S10: the bug form's preview (BHV-028), so the SPA can show it without downloading the file. */
    @Test
    void anAttachmentIsListedWithThePagesPreview() {
        loginAsScooby();
        upload("long.txt", "text/plain", "The first thirty bytes are shown, the rest aren't.".getBytes(StandardCharsets.UTF_8));
        upload("dot.png", "image/png", new byte[] {(byte) 0x89, 'P', 'N', 'G'});

        JsonNode attachments = json(web.get(BUG)).get("attachments");

        assertThat(attachments.get(0).get("preview").asString()).isEqualTo("The first thirty bytes are sho");
        assertThat(attachments.get(1).get("preview").asString()).isEqualTo("[Binary File]");
    }

    @Test
    void binaryFilesAndAnyNameSurvive() {
        loginAsScooby();
        byte[] png = new byte[300 * 1024];
        new Random(6).nextBytes(png);

        assertThat(upload("résumé ✓.png", "image/png", png).status()).isEqualTo(201);
        assertThat(upload("empty.bin", "application/octet-stream", new byte[0]).status()).isEqualTo(201);

        Page download = web.get(BUG + "/attachments/0");
        assertThat(download.bytes()).isEqualTo(png);
        assertThat(download.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("image/png"));
        assertThat(download.header("Content-Disposition"))
                .hasValue("attachment;filename=\"r_sum_ _.png\";filename*=UTF-8''r%C3%A9sum%C3%A9%20%E2%9C%93.png");
        assertThat(web.get(BUG + "/attachments/1").bytes()).isEmpty();
    }

    @Test
    void aFileSentWithoutAContentTypeIsStoredAsBinaryAndTheBugStillShows() {
        loginAsScooby();

        Page added = upload("mystery", null, new byte[] {1, 2, 3});

        assertThat(added.status()).as(added.body()).isEqualTo(201);
        assertThat(json(added).get("contentType").asString()).isEqualTo("application/octet-stream");
        Page bug = web.get(ApiPaths.BASE + "/bugs/1");
        assertThat(bug.status()).isEqualTo(200);
        assertThat(bug.body()).contains("mystery").contains("[Binary File]");
    }

    @Test
    void aContentTypeThatIsNotOneDownloadsAsBinary() {
        loginAsScooby();
        assertThat(upload("odd.dat", "not a type", new byte[] {7}).status()).isEqualTo(201);

        Page download = web.get(BUG + "/attachments/0");

        assertThat(download.status()).isEqualTo(200);
        assertThat(download.header("Content-Type")).hasValue("application/octet-stream");
        assertThat(download.bytes()).containsExactly(7);
    }

    @Test
    void anUploadWithoutANamedFileIsA400Problem() {
        loginAsScooby();

        Page noFile = web.upload(BUG + "/attachments", "other", "x.txt", "text/plain", new byte[] {'x'}, true);
        assertProblem(noFile, 400);
        assertThat(json(noFile).get("errors").get(0).get("field").asString()).isEqualTo("file");
        Page noName = upload("", "text/plain", new byte[] {'x'});
        assertProblem(noName, 400);
        assertThat(json(noName).get("errors").get(0).get("field").asString()).isEqualTo("file");
        assertThat(json(web.get(BUG)).get("attachments").size()).isZero();
    }

    @Test
    void anAddressThatNamesNoBugOrAttachmentIsA404Problem() {
        loginAsScooby();
        upload("one.txt", "text/plain", new byte[] {'1'});

        assertProblem(web.upload(ApiPaths.BASE + "/bugs/999/attachments", "file", "a.txt", "text/plain", new byte[] {'a'},
                true), 404);
        assertProblem(web.get(ApiPaths.BASE + "/bugs/999/attachments/0"), 404);
        assertProblem(web.get(BUG + "/attachments/1"), 404);
        assertProblem(web.get(BUG + "/attachments/-1"), 404);
        assertProblem(web.get(BUG + "/attachments/first"), 400);
    }

    @Test
    void anUploadNeedsALoginAndTheCsrfHeader() {
        assertProblem(upload("anon.txt", "text/plain", new byte[] {'a'}), 401);
        assertProblem(web.get(BUG + "/attachments/0"), 401);
        loginAsScooby();

        Page forged = web.upload(BUG + "/attachments", "file", "forged.txt", "text/plain", new byte[] {'f'}, false);

        assertThat(forged.status()).isEqualTo(403);
        assertThat(json(web.get(BUG)).get("attachments").size()).isZero();
    }

    @Test
    void aFileOverTheLimitIsA413Problem() {
        loginAsScooby();

        Page tooBig = upload("big.bin", "application/octet-stream", new byte[2 * 1024 * 1024 + 1]);

        assertProblem(tooBig, 413);
        assertThat(JSON.readTree(tooBig.body()).get("detail").asString()).isEqualTo("The request is over the 2 MB limit.");
        assertThat(json(web.get(BUG)).get("attachments").size()).isZero();
    }

    /** DEV-046: the limit is 2 MB for the whole request, as the Hono back end keeps files in D1. */
    @Test
    void aFileUnderTwoMegabytesIsKept() {
        loginAsScooby();

        assertThat(upload("under.bin", "application/octet-stream", new byte[2 * 1024 * 1024 - 1000]).status()).isEqualTo(201);
    }

    /** BUG-104: a body that wasn't multipart was a 405 naming the method it had used; it is a 415. */
    @Test
    void BUG104_anUploadThatIsntMultipartIsA415() {
        loginAsScooby();

        Page json = web.json("POST", BUG + "/attachments", "{}");

        assertThat(json.status()).as(json.body()).isEqualTo(415);
        assertThat(json.header("Accept")).contains("multipart/form-data");
        assertThat(JSON.readTree(json.body()).get("detail").asString())
                .isEqualTo("Content-Type 'application/json;charset=UTF-8' is not supported.");
    }
}
