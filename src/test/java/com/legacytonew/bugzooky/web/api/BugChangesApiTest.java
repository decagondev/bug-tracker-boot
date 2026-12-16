package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W19.S5 (US-39, ADR-022, DEV-048): {@code GET /api/v1/bugs/{id}/history} lists the changes saved to a bug,
 * oldest first: who saved each, when, and every field it changed, from what to what, as the form shows them.
 * A save that changes nothing, and filing a bug, record none; adding a file records one.
 */
class BugChangesApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String BUGS = ApiPaths.BASE + "/bugs";

    private static JsonNode json(Page page) {
        assertThat(page.status()).as(page.body()).isLessThan(300);
        return JSON.readTree(page.body());
    }

    /** Bug 1 as it is seeded, with these changes; its component 2 and owner velma (id 3) unless changed. */
    private static String bugOne(int version, String status, String percent, int componentId, int ownerId) {
        return """
                {"version": %d, "shortDescription": "Another bug!  Oh no!.",
                 "longDescription": "How terrible - I found another bug.", "componentId": %d, "ownerId": %d,
                 "priority": "Blocker", "status": "%s", "percentComplete": %s}"""
                .formatted(version, componentId, ownerId, status, percent);
    }

    private static List<String> changes(JsonNode change) {
        return change.get("changes").valueStream()
                .map(f -> f.get("field").asString() + ": " + shown(f.get("from")) + " -> " + shown(f.get("to")))
                .toList();
    }

    private static String shown(JsonNode value) {
        return value == null || value.isNull() ? "none" : value.asString();
    }

    private JsonNode history(int id) {
        return json(web.get(BUGS + "/" + id + "/history"));
    }

    private int ownerIdOf(int bug) {
        return json(web.get(BUGS + "/" + bug)).get("owner").get("id").asInt();
    }

    @Test
    void aBugHasNoChangesAtFirst() {
        loginAsScooby();

        assertThat(history(1).size()).isZero();
    }

    @Test
    void eachSaveRecordsWhoChangedWhatFromWhatToWhatOldestFirst() {
        loginAsScooby();
        int velma = ownerIdOf(1);

        json(web.json("PUT", BUGS + "/1", bugOne(0, "Resolved", "0.25", 2, velma)));
        json(web.json("PUT", BUGS + "/1", bugOne(1, "Resolved", "1", 2, velma)));

        JsonNode listed = history(1);
        assertThat(listed.size()).isEqualTo(2);
        JsonNode first = listed.get(0);
        assertThat(first.get("author").get("username").asString()).isEqualTo("scooby");
        assertThat(Instant.parse(first.get("changedDate").asString())).isAfter(Instant.now().minusSeconds(60));
        assertThat(changes(first)).containsExactly("status: Assigned -> Resolved", "percentComplete: none -> 25%");
        assertThat(changes(listed.get(1))).containsExactly("percentComplete: 25% -> 100%");
        assertThat(listed.get(1).get("id").asInt()).isGreaterThan(first.get("id").asInt());
    }

    @Test
    void theComponentAndOwnerAreShownByNameAndUsername() {
        loginAsScooby();
        int velma = ownerIdOf(1);

        json(web.json("PUT", BUGS + "/1", bugOne(0, "Assigned", "null", 0, 0)));

        assertThat(changes(history(1).get(0)))
                .containsExactly("component: Component 2 -> Component 0", "owner: velma -> scooby");
        assertThat(velma).isNotZero();
    }

    @Test
    void aSaveThatChangesNothingRecordsNothing() {
        loginAsScooby();

        json(web.json("PUT", BUGS + "/1", bugOne(0, "Assigned", "null", 2, ownerIdOf(1))));

        assertThat(history(1).size()).isZero();
    }

    @Test
    void theBulkSaveRecordsTheBugsItChangesButNotTheOnesItFiles() {
        loginAsScooby();
        int velma = ownerIdOf(1);

        JsonNode saved = json(web.json("POST", BUGS + "/batch", """
                {"bugs": [
                  {"id": 1, "version": 0, "shortDescription": "Another bug!  Oh no!.",
                   "longDescription": "How terrible - I found another bug.", "componentId": 2, "ownerId": %d,
                   "priority": "Low", "status": "Assigned"},
                  {"shortDescription": "Filed in bulk just now", "longDescription": "A new one, filed with the bulk form", "componentId": 1,
                   "ownerId": 1, "priority": "Low", "status": "New"}
                ]}""".formatted(velma)));

        assertThat(changes(history(1).get(0))).containsExactly("priority: Blocker -> Low");
        assertThat(history(saved.get("bugs").get(1).get("id").asInt()).size()).isZero();
    }

    @Test
    void addingAFileRecordsIt() {
        loginAsScooby();

        web.upload(BUGS + "/1/attachments", "file", "notes.txt", "text/plain",
                "Some notes".getBytes(StandardCharsets.UTF_8), true);

        assertThat(changes(history(1).get(0))).containsExactly("attachment: none -> notes.txt");
    }

    @Test
    void aFiledBugHasNoChangesAndCommentsAreNotChanges() {
        loginAsScooby();

        int id = json(web.json("POST", BUGS, """
                {"shortDescription": "Filed to see its history", "longDescription": "Nothing yet",
                 "priority": "Low", "status": "New"}""")).get("id").asInt();
        json(web.json("POST", BUGS + "/" + id + "/comments", "{\"text\": \"A remark\"}"));

        assertThat(history(id).size()).isZero();
    }

    @Test
    void anUnknownBugIsA404AndSomeoneSignedOutA401() {
        Page anonymous = web.get(BUGS + "/1/history");
        loginAsScooby();
        Page unknown = web.get(BUGS + "/999/history");

        assertThat(anonymous.status()).isEqualTo(401);
        assertThat(unknown.status()).isEqualTo(404);
        assertThat(unknown.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
    }
}
