package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W19.S3 (US-39, ADR-022, DEV-048): {@code GET /api/v1/bugs/{id}/comments} lists a bug's comments, oldest first,
 * and {@code POST} adds one by whoever is signed in: its text trimmed, 1 to 4,000 characters. A comment leaves
 * the bug, its version and its last change as they were.
 */
class CommentsApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String COMMENTS = ApiPaths.BASE + "/bugs/2/comments";

    private static JsonNode json(Page page) {
        return JSON.readTree(page.body());
    }

    private static String text(String text) {
        return "{\"text\": " + JSON.writeValueAsString(text) + "}";
    }

    private static void assertProblem(Page page, int status) {
        assertThat(page.status()).as(page.body()).isEqualTo(status);
        assertThat(page.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
    }

    @Test
    void aBugHasNoCommentsAtFirst() {
        loginAsScooby();

        Page listed = web.get(COMMENTS);

        assertThat(listed.status()).isEqualTo(200);
        assertThat(json(listed).size()).isZero();
    }

    @Test
    void aCommentIsAddedByWhoeverIsSignedInTrimmedAndListedOldestFirst() {
        loginAsScooby();

        Page added = web.json("POST", COMMENTS, text("  It fails on Tuesdays.  "));
        web.json("POST", COMMENTS, text("And on Wednesdays."));

        assertThat(added.status()).as(added.body()).isEqualTo(201);
        JsonNode comment = json(added);
        assertThat(added.location()).hasValue("/examples" + COMMENTS + "/" + comment.get("id").asInt());
        assertThat(comment.get("text").asString()).isEqualTo("It fails on Tuesdays.");
        assertThat(comment.get("author").get("username").asString()).isEqualTo("scooby");
        assertThat(Instant.parse(comment.get("createdDate").asString())).isAfter(Instant.now().minusSeconds(60));
        List<String> texts = json(web.get(COMMENTS)).valueStream().map(c -> c.get("text").asString()).toList();
        assertThat(texts).containsExactly("It fails on Tuesdays.", "And on Wednesdays.");
        assertThat(json(web.get(COMMENTS)).get(0)).isEqualTo(comment);
    }

    @Test
    void aCommentLeavesTheBugItsVersionAndItsLastChange() {
        loginAsScooby();
        JsonNode before = json(web.get(ApiPaths.BASE + "/bugs/2"));

        web.json("POST", COMMENTS, text("Just a remark."));

        JsonNode after = json(web.get(ApiPaths.BASE + "/bugs/2"));
        assertThat(after.get("version")).isEqualTo(before.get("version"));
        assertThat(after.get("updatedDate")).isEqualTo(before.get("updatedDate"));
    }

    @Test
    void aBlankOrTooLongCommentIsRefusedByItsField() {
        loginAsScooby();

        Page blank = web.json("POST", COMMENTS, text("   "));
        Page missing = web.json("POST", COMMENTS, "{}");
        Page tooLong = web.json("POST", COMMENTS, text("x".repeat(4001)));

        assertProblem(blank, 400);
        assertThat(json(blank).get("errors").get(0).get("field").asString()).isEqualTo("text");
        assertThat(json(blank).get("errors").get(0).get("message").asString()).isEqualTo("is required");
        assertProblem(missing, 400);
        assertThat(json(missing).get("errors").get(0).get("message").asString()).isEqualTo("is required");
        assertProblem(tooLong, 400);
        assertThat(json(tooLong).get("errors").get(0).get("message").asString())
                .isEqualTo("must be at most 4000 characters, not 4001");
        assertThat(web.json("POST", COMMENTS, text("x".repeat(4000))).status()).isEqualTo(201);
    }

    @Test
    void anUnknownBugIsA404Problem() {
        loginAsScooby();

        assertProblem(web.get(ApiPaths.BASE + "/bugs/999/comments"), 404);
        assertProblem(web.json("POST", ApiPaths.BASE + "/bugs/999/comments", text("Hello?")), 404);
    }

    @Test
    void someoneNotSignedInCanNeitherReadNorAdd() {
        assertProblem(web.get(COMMENTS), 401);
    }
}
