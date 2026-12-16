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
 * W19.S1 (US-39, ADR-022): every bug says when it was last changed ({@code updatedDate}) and who filed it
 * ({@code reporter}). A save that changes something moves the time on, as it does the version; one that
 * changes nothing leaves both. A new bug was last changed when it was filed. Bugs from before name no reporter.
 */
class BugHistoryFieldsApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String BUGS = ApiPaths.BASE + "/bugs";

    private static String body(String shortDescription, Integer version) {
        return """
                {"shortDescription": "%s", "longDescription": "Steps: open it, watch it fail.",
                 "status": "Assigned", "priority": "Critical", "componentId": 1, "ownerId": 2,
                 "dueDate": "2027-01-31", "percentComplete": 0.4%s}"""
                .formatted(shortDescription, version == null ? "" : ", \"version\": " + version);
    }

    private static JsonNode json(Page page) {
        assertThat(page.status()).as(page.body()).isLessThan(300);
        return JSON.readTree(page.body());
    }

    private JsonNode bug(int id) {
        return json(web.get(BUGS + "/" + id));
    }

    private static Instant updated(JsonNode bug) {
        return Instant.parse(bug.get("updatedDate").asString());
    }

    @Test
    void aBugFromBeforeNamesNoReporterAndWasLastChangedWhenFiled() {
        loginAsScooby();

        JsonNode bug = bug(1);

        assertThat(bug.get("reporter").isNull()).isTrue();
        assertThat(bug.get("updatedDate")).isEqualTo(bug.get("openDate"));
    }

    @Test
    void aNewBugNamesWhoFiledItAndWasLastChangedWhenFiled() {
        loginAsScooby();

        JsonNode bug = json(web.json("POST", BUGS, body("Printer on fire", null)));

        assertThat(bug.get("reporter").get("username").asString()).isEqualTo("scooby");
        assertThat(bug.get("reporter").get("firstName").asString()).isEqualTo("Scooby");
        assertThat(bug.get("updatedDate")).isEqualTo(bug.get("openDate"));
        assertThat(bug(bug.get("id").asInt())).isEqualTo(bug);
    }

    @Test
    void aChangeMovesTheTimeOnAndKeepsTheReporter() throws InterruptedException {
        loginAsScooby();
        JsonNode filed = json(web.json("POST", BUGS, body("Filed", null)));
        int id = filed.get("id").asInt();
        Thread.sleep(5); // the change in a later millisecond than the filing, on a fast machine too

        JsonNode changed = json(web.json("PUT", BUGS + "/" + id, body("Changed", filed.get("version").asInt())));

        assertThat(updated(changed)).isAfter(updated(filed));
        assertThat(changed.get("openDate")).isEqualTo(filed.get("openDate"));
        assertThat(changed.get("reporter")).isEqualTo(filed.get("reporter"));
    }

    @Test
    void aSaveThatChangesNothingKeepsTheTimeAndTheVersion() {
        loginAsScooby();
        JsonNode filed = json(web.json("POST", BUGS, body("As it is", null)));
        int id = filed.get("id").asInt();

        JsonNode same = json(web.json("PUT", BUGS + "/" + id, body("As it is", filed.get("version").asInt())));

        assertThat(same.get("updatedDate")).isEqualTo(filed.get("updatedDate"));
        assertThat(same.get("version")).isEqualTo(filed.get("version"));
    }

    @Test
    void attachingAFileMovesTheTimeOn() {
        loginAsScooby();
        JsonNode before = bug(2);

        web.upload(BUGS + "/2/attachments", "file", "notes.txt", "text/plain",
                "a note".getBytes(StandardCharsets.UTF_8), true);

        assertThat(updated(bug(2))).isAfter(updated(before));
    }

    @Test
    void aBulkSaveNamesWhoAddedEachNewBugAndMovesOnlyTheChangedOnes() {
        loginAsScooby();
        JsonNode edited = bug(2);
        JsonNode untouched = bug(3);

        JsonNode saved = json(web.json("POST", BUGS + "/batch", """
                {"bugs": [
                  {"componentId": 1, "ownerId": 2, "priority": "High", "shortDescription": "Added in bulk",
                   "longDescription": "Added on the Bulk page, in a row."},
                  {"id": 2, "version": %d, "componentId": 1, "ownerId": 2, "priority": "High",
                   "shortDescription": "Edited in bulk", "longDescription": "Changed on the Bulk page, in a row."},
                  {"id": 3, "version": %d, "componentId": %d, "ownerId": %d, "priority": "%s",
                   "shortDescription": %s, "longDescription": %s}
                ]}""".formatted(edited.get("version").asInt(), untouched.get("version").asInt(),
                untouched.get("component").get("id").asInt(), untouched.get("owner").get("id").asInt(),
                untouched.get("priority").asString(), untouched.get("shortDescription"),
                untouched.get("longDescription"))));

        List<JsonNode> bugs = saved.get("bugs").valueStream().toList();
        assertThat(bugs.get(0).get("reporter").get("username").asString()).isEqualTo("scooby");
        assertThat(bugs.get(0).get("updatedDate").isNull()).isFalse();
        assertThat(updated(bugs.get(1))).isAfter(updated(edited));
        assertThat(bugs.get(1).get("reporter").isNull()).isTrue();
        assertThat(bugs.get(2).get("updatedDate")).isEqualTo(untouched.get("updatedDate"));
    }

    @Test
    void theListShowsWhenEachBugWasLastChangedAndSortsByIt() {
        loginAsScooby();
        JsonNode third = bug(3);
        json(web.json("PUT", BUGS + "/3", body("Changed last", third.get("version").asInt())));

        JsonNode page = json(web.get(BUGS + "?sort=updatedDate,desc"));

        JsonNode first = page.get("items").get(0);
        assertThat(first.get("id").asInt()).isEqualTo(3);
        assertThat(first.get("updatedDate").isNull()).isFalse();
        assertThat(first.has("reporter")).isFalse();
    }
}
