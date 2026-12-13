package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.web.mvc.admin.AdministerController;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W6.S4: {@code POST /api/v1/bugs} files a bug and {@code PUT /api/v1/bugs/{id}} replaces one, with the
 * pages' rules: both descriptions required, the percent complete a fraction from 0 to 1, a component and
 * owner that exist. A change must send the version it read (DEV-036): an older one is a 409 problem.
 */
class BugWritesApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String BUGS = ApiPaths.BASE + "/bugs";

    private static String body(String shortDescription, Integer version) {
        return """
                {"shortDescription": %s, "longDescription": "Steps: open it, watch it fail.",
                 "status": "Assigned", "priority": "Critical", "componentId": 1, "ownerId": 2,
                 "dueDate": "2027-01-31", "percentComplete": 0.4%s}"""
                .formatted(shortDescription == null ? "null" : "\"" + shortDescription + "\"",
                        version == null ? "" : ", \"version\": " + version);
    }

    private static JsonNode json(Page page) {
        return JSON.readTree(page.body());
    }

    private static void assertProblem(Page page, int status) {
        assertThat(page.status()).as(page.body()).isEqualTo(status);
        assertThat(page.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
    }

    @Test
    void aNewBugIsFiledWithTodaysOpenDateAndTheNextId() {
        loginAsScooby();

        Page created = web.json("POST", BUGS, body("Printer on fire", null));

        assertThat(created.status()).as(created.body()).isEqualTo(201);
        assertThat(created.location()).hasValue("/examples" + BUGS + "/5");
        JsonNode bug = json(created);
        assertThat(bug.get("id").asInt()).isEqualTo(5);
        assertThat(bug.get("shortDescription").asString()).isEqualTo("Printer on fire");
        assertThat(bug.get("status").asString()).isEqualTo("Assigned");
        assertThat(bug.get("priority").asString()).isEqualTo("Critical");
        assertThat(bug.get("component").get("id").asInt()).isEqualTo(1);
        assertThat(bug.get("owner").get("username").asString()).isEqualTo("scrappy");
        assertThat(bug.get("dueDate").asString()).isEqualTo("2027-01-31");
        assertThat(bug.get("percentComplete").asDouble()).isEqualTo(0.4, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(bug.get("openDate").isNull()).isFalse();
        assertThat(bugListRows()).anySatisfy(row -> assertThat(row).contains("Printer on fire"));
    }

    @Test
    void aChangeReplacesTheBugAndMovesItsVersionOn() {
        loginAsScooby();
        JsonNode before = json(web.get(BUGS + "/2"));

        Page changed = web.json("PUT", BUGS + "/2", body("Three bugs, now four", before.get("version").asInt()));

        assertThat(changed.status()).as(changed.body()).isEqualTo(200);
        JsonNode after = json(changed);
        assertThat(after.get("shortDescription").asString()).isEqualTo("Three bugs, now four");
        assertThat(after.get("openDate")).isEqualTo(before.get("openDate"));
        assertThat(after.get("version").asInt()).isGreaterThan(before.get("version").asInt());
        assertThat(json(web.get(BUGS + "/2")).get("shortDescription").asString()).isEqualTo("Three bugs, now four");
    }

    @Test
    void aChangeFromAnOlderVersionIsA409ProblemAndChangesNothing() {
        loginAsScooby();
        int version = json(web.get(BUGS + "/2")).get("version").asInt();
        assertThat(web.json("PUT", BUGS + "/2", body("First save", version)).status()).isEqualTo(200);

        Page stale = web.json("PUT", BUGS + "/2", body("Second save", version));

        assertProblem(stale, 409);
        assertThat(stale.body()).contains("2");
        assertThat(json(web.get(BUGS + "/2")).get("shortDescription").asString()).isEqualTo("First save");
    }

    @Test
    void aChangeMustSendItsVersion() {
        loginAsScooby();

        Page refused = web.json("PUT", BUGS + "/2", body("No version", null));

        assertProblem(refused, 400);
        assertThat(json(refused).get("errors").get(0).get("field").asString()).isEqualTo("version");
    }

    @Test
    void everyBrokenRuleIsNamedByItsField() {
        loginAsScooby();

        Page refused = web.json("POST", BUGS, """
                {"shortDescription": " ", "status": "Sleeping", "priority": "Urgent", "componentId": 99,
                 "ownerId": 98, "percentComplete": 1.5}""");

        assertProblem(refused, 400);
        List<String> fields = json(refused).get("errors").valueStream().map(e -> e.get("field").asString()).toList();
        assertThat(fields).containsExactly("shortDescription", "longDescription", "status", "priority", "componentId",
                "ownerId", "percentComplete");
        assertThat(refused.body()).contains("99").contains("98");
        assertThat(bugListRows()).hasSize(5);
    }

    @Test
    void aBodyThatIsNotJsonIsA400Problem() {
        loginAsScooby();

        Page notJson = web.json("POST", BUGS, "{not json");
        assertProblem(notJson, 400);
        assertThat(json(notJson).get("detail").asString()).isEqualTo("The body isn't valid JSON.");
        assertThat(json(notJson).has("errors")).isFalse();
    }

    /** W6.S10: a value that can't be read as its field's type names the field, as a broken rule does. */
    @Test
    void aValueThatCannotBeReadNamesItsField() {
        loginAsScooby();

        Page date = web.json("POST", BUGS, "{\"dueDate\": \"31/12/2026\"}");
        Page percent = web.json("POST", BUGS, "{\"percentComplete\": \"half\"}");
        Page inBatch = web.json("POST", BUGS + "/batch", "{\"bugs\": [{}, {\"componentId\": \"one\"}]}");
        Page wrongShape = web.json("POST", BUGS, "{\"shortDescription\": {\"text\": \"x\"}}");

        assertProblem(date, 400);
        assertThat(json(date).get("errors").get(0).get("field").asString()).isEqualTo("dueDate");
        assertThat(json(date).get("errors").get(0).get("message").asString())
                .isEqualTo("can't be read as a date (yyyy-mm-dd): 31/12/2026");
        assertThat(json(percent).get("errors").get(0).get("message").asString()).isEqualTo("can't be read as a number: half");
        assertThat(json(inBatch).get("errors").get(0).get("field").asString()).isEqualTo("bugs[1].componentId");
        assertThat(json(inBatch).get("errors").get(0).get("message").asString()).isEqualTo("can't be read as a whole number: one");
        assertThat(json(wrongShape).get("errors").get(0).get("field").asString()).isEqualTo("shortDescription");
        assertThat(json(wrongShape).get("errors").get(0).get("message").asString()).isEqualTo("can't be read as text");
        assertThat(json(date).get("detail").asString()).isEqualTo("The request breaks 1 rule(s): see errors.");
        Page notAnObject = web.json("POST", BUGS, "[]");
        assertProblem(notAnObject, 400);
        assertThat(json(notAnObject).has("errors")).as("no field to name").isFalse();
        Page empty = web.json("POST", BUGS, "");
        assertProblem(empty, 400);
        assertThat(json(empty).has("errors")).isFalse();
    }

    @Test
    void anUnknownBugIsA404Problem() {
        loginAsScooby();

        assertProblem(web.json("PUT", BUGS + "/999", body("Nobody", 0)), 404);
    }

    @Test
    void aDeletedComponentOrOwnerTheBugAlreadyHasIsKept() {
        loginAsScooby();
        web.get(AdministerController.COMPONENTS).formFor("AdministerComponents.action").add("deleteIds", "2").submit("save");
        JsonNode bug = json(web.get(BUGS + "/1"));
        assertThat(bug.get("component").get("id").asInt()).isEqualTo(2);

        Page kept = web.json("PUT", BUGS + "/1", """
                {"shortDescription": "Still here", "longDescription": "x", "componentId": 2, "ownerId": 4,
                 "version": %d}""".formatted(bug.get("version").asInt()));

        assertThat(kept.status()).as(kept.body()).isEqualTo(200);
        assertThat(json(kept).get("component").get("name").asString()).isEqualTo("Component 2");
        Page newBug = web.json("POST", BUGS, """
                {"shortDescription": "New", "longDescription": "x", "componentId": 2}""");
        assertProblem(newBug, 400);
    }

    @Test
    void optionalFieldsMayBeLeftOutAndClearOnAChange() {
        loginAsScooby();
        JsonNode bug = json(web.get(BUGS + "/0"));

        Page changed = web.json("PUT", BUGS + "/0", """
                {"shortDescription": "Bare", "longDescription": "Only the text", "version": %d}"""
                .formatted(bug.get("version").asInt()));

        assertThat(changed.status()).as(changed.body()).isEqualTo(200);
        JsonNode after = json(changed);
        assertThat(after.get("status").isNull()).isTrue();
        assertThat(after.get("component").isNull()).isTrue();
        assertThat(after.get("owner").isNull()).isTrue();
    }

    @Test
    void writesNeedTheCsrfTokenAndALogin() {
        Page anonymous = web.json("POST", BUGS, body("Anon", null));
        assertProblem(anonymous, 401);

        loginAsScooby();
        Page withoutToken = web.jsonWithoutToken("POST", BUGS, body("Cross-site", null));
        assertProblem(withoutToken, 403);
        assertThat(bugListRows()).hasSize(5);
    }

    @Test
    void theContractDescribesTheWrites() {
        String contract = web.get(ApiPaths.OPENAPI).body();

        assertThat(contract).contains("\"post\"").contains("\"put\"").contains("\"BugInput\"");
    }
}
