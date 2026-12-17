package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W20.S3 (US-40): {@code PUT /api/v1/bugs/{id}/comments/{commentId}} changes a comment's text and marks it
 * edited, and {@code DELETE} removes it, each only by the person who wrote it; anyone else is a 403 problem.
 * An unknown comment, or one on another bug, is a 404 problem; the text is checked as when it was added.
 */
class CommentEditApiTest extends BugzookyWebTest {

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

    private int added(String text) {
        Page added = web.json("POST", COMMENTS, text(text));
        assertThat(added.status()).as(added.body()).isEqualTo(201);
        assertThat(json(added).get("editedDate").isNull()).as("a new comment is not edited").isTrue();
        return json(added).get("id").asInt();
    }

    @Test
    void theAuthorChangesTheTextTrimmedAndItIsMarkedEdited() {
        loginAsScooby();
        int id = added("It fails on Tuesdays.");

        Page edited = web.json("PUT", COMMENTS + "/" + id, text("  It fails on Mondays.  "));

        assertThat(edited.status()).as(edited.body()).isEqualTo(200);
        assertThat(json(edited).get("text").asString()).isEqualTo("It fails on Mondays.");
        assertThat(json(edited).get("id").asInt()).isEqualTo(id);
        assertThat(Instant.parse(json(edited).get("editedDate").asString())).isAfter(Instant.now().minusSeconds(60));
        JsonNode listed = json(web.get(COMMENTS)).get(0);
        assertThat(listed.get("text").asString()).isEqualTo("It fails on Mondays.");
        assertThat(listed.get("editedDate").isNull()).isFalse();
    }

    @Test
    void theAuthorDeletesIt() {
        loginAsScooby();
        int gone = added("Wrong bug, sorry.");
        added("Kept.");

        Page deleted = web.json("DELETE", COMMENTS + "/" + gone, "");

        assertThat(deleted.status()).as(deleted.body()).isEqualTo(204);
        assertThat(json(web.get(COMMENTS)).valueStream().map(c -> c.get("text").asString())).containsExactly("Kept.");
        assertProblem(web.json("DELETE", COMMENTS + "/" + gone, ""), 404);
    }

    @Test
    void someoneElseMayNeitherChangeNorDeleteIt() {
        loginAsScooby();
        int id = added("Scooby's own words.");
        loginAs("shaggy", "shaggy");

        assertProblem(web.json("PUT", COMMENTS + "/" + id, text("Like, mine now.")), 403);
        assertProblem(web.json("DELETE", COMMENTS + "/" + id, ""), 403);
        assertThat(json(web.get(COMMENTS)).get(0).get("text").asString()).isEqualTo("Scooby's own words.");
    }

    @Test
    void anUnknownCommentOrOneOnAnotherBugIsNotFoundAndTheTextIsChecked() {
        loginAsScooby();
        int id = added("On bug 2.");

        assertProblem(web.json("PUT", COMMENTS + "/99", text("x")), 404);
        assertProblem(web.json("PUT", ApiPaths.BASE + "/bugs/3/comments/" + id, text("x")), 404);
        assertProblem(web.json("DELETE", ApiPaths.BASE + "/bugs/3/comments/" + id, ""), 404);
        assertProblem(web.json("PUT", ApiPaths.BASE + "/bugs/99/comments/" + id, text("x")), 404);
        assertProblem(web.json("PUT", COMMENTS + "/abc", text("x")), 400);
        assertProblem(web.json("PUT", COMMENTS + "/" + id, text("   ")), 400);
        assertProblem(web.json("PUT", COMMENTS + "/" + id, text("x".repeat(4001))), 400);
        assertThat(json(web.get(COMMENTS)).get(0).get("text").asString()).isEqualTo("On bug 2.");
    }
}
