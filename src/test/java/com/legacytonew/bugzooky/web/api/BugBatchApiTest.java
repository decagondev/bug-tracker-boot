package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.web.mvc.admin.AdministerController;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W6.S5: {@code POST /api/v1/bugs/batch} adds and edits several bugs at once with the Bulk page's rules
 * (BHV-034, BHV-036): every row needs a component, owner, priority, a short description of at most 75
 * characters and a long one of at least 25; only those five fields change; a bug added here has no open
 * date and no status, as on the page. All or nothing: one broken rule or one stale version and no row is
 * saved (DEV-013, DEV-036).
 */
class BugBatchApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String BATCH = ApiPaths.BASE + "/bugs/batch";
    private static final String LONG = "Steps to reproduce: open it and watch.";

    private static String row(Integer id, Integer version, String shortDescription) {
        return """
                {%s"componentId": 1, "ownerId": 2, "priority": "High", "shortDescription": "%s", "longDescription": "%s"}"""
                .formatted(id == null ? "" : "\"id\": " + id + ", " + (version == null ? "" : "\"version\": " + version + ", "),
                        shortDescription, LONG);
    }

    private static String batch(String... rows) {
        return "{\"bugs\": [" + String.join(", ", rows) + "]}";
    }

    private static JsonNode json(Page page) {
        return JSON.readTree(page.body());
    }

    private int version(int id) {
        return json(web.get(ApiPaths.BASE + "/bugs/" + id)).get("version").asInt();
    }

    private static List<String> fields(Page refused) {
        assertThat(refused.status()).as(refused.body()).isEqualTo(400);
        assertThat(refused.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        return json(refused).get("errors").valueStream().map(e -> e.get("field").asString()).toList();
    }

    @Test
    void addsAndEditsInOneRequestChangingOnlyTheBulkFields() {
        loginAsScooby();
        JsonNode before = json(web.get(ApiPaths.BASE + "/bugs/2"));

        Page saved = web.json("POST", BATCH, batch(row(2, before.get("version").asInt(), "Edited in bulk"),
                row(null, null, "Added in bulk")));

        assertThat(saved.status()).as(saved.body()).isEqualTo(200);
        JsonNode bugs = json(saved).get("bugs");
        assertThat(bugs.size()).isEqualTo(2);
        JsonNode edited = bugs.get(0);
        assertThat(edited.get("id").asInt()).isEqualTo(2);
        assertThat(edited.get("shortDescription").asString()).isEqualTo("Edited in bulk");
        assertThat(edited.get("priority").asString()).isEqualTo("High");
        assertThat(edited.get("owner").get("id").asInt()).isEqualTo(2);
        assertThat(edited.get("status")).as("not a bulk field").isEqualTo(before.get("status"));
        assertThat(edited.get("openDate")).isEqualTo(before.get("openDate"));
        assertThat(edited.get("dueDate")).isEqualTo(before.get("dueDate"));
        assertThat(edited.get("version").asInt()).isGreaterThan(before.get("version").asInt());
        JsonNode added = bugs.get(1);
        assertThat(added.get("id").asInt()).isEqualTo(5);
        assertThat(added.get("openDate").isNull()).as("BHV-036").isTrue();
        assertThat(added.get("status").isNull()).as("BHV-036").isTrue();
        assertThat(added.get("component").get("id").asInt()).isEqualTo(1);
        assertThat(bugListRows()).anySatisfy(r -> assertThat(r).contains("Added in bulk"))
                .anySatisfy(r -> assertThat(r).contains("Edited in bulk"));
    }

    @Test
    void theBulkRulesAreStricterAndEveryBrokenRuleIsNamedByRowAndField() {
        loginAsScooby();

        Page refused = web.json("POST", BATCH, batch(row(null, null, "Fine"), """
                {"shortDescription": "%s", "longDescription": "Too short"}""".formatted("x".repeat(76)), """
                {"componentId": 99, "ownerId": 98, "priority": "Urgent", "shortDescription": " ",
                 "longDescription": "%s"}""".formatted(LONG)));

        assertThat(fields(refused)).containsExactly(
                "bugs[1].componentId", "bugs[1].ownerId", "bugs[1].priority", "bugs[1].shortDescription",
                "bugs[1].longDescription",
                "bugs[2].componentId", "bugs[2].ownerId", "bugs[2].priority", "bugs[2].shortDescription");
        assertThat(refused.body()).contains("75").contains("25").contains("99").contains("98").contains("Urgent");
        assertThat(bugListRows()).as("nothing saved, not even the good row").hasSize(5);
    }

    @Test
    void theLimitsAreSeventyFiveAndTwentyFiveCharactersExactly() {
        loginAsScooby();
        String atLimits = """
                {"componentId": 1, "ownerId": 2, "priority": "Low", "shortDescription": "%s", "longDescription": "%s"}"""
                .formatted("s".repeat(75), "l".repeat(25));
        String past = """
                {"componentId": 1, "ownerId": 2, "priority": "Low", "shortDescription": "%s", "longDescription": "%s"}"""
                .formatted("s".repeat(76), "l".repeat(24));

        assertThat(fields(web.json("POST", BATCH, batch(past)))).containsExactly("bugs[0].shortDescription",
                "bugs[0].longDescription");
        Page saved = web.json("POST", BATCH, batch(atLimits));
        assertThat(saved.status()).as(saved.body()).isEqualTo(200);
    }

    @Test
    void aNullRowIsNamedAndABlankLongDescriptionIsOnlyRequired() {
        loginAsScooby();
        String blankLong = """
                {"componentId": 1, "ownerId": 2, "priority": "Low", "shortDescription": "Blank", "longDescription": "  "}""";

        Page refused = web.json("POST", BATCH, batch(row(null, null, "Fine"), "null", blankLong));

        assertThat(fields(refused)).containsExactly("bugs[1]", "bugs[2].longDescription");
        assertThat(json(refused).get("errors").get(1).get("message").asString()).isEqualTo("is required");
    }

    @Test
    void aBatchMustListAtLeastOneBugAndAtMostAHundred() {
        loginAsScooby();

        assertThat(fields(web.json("POST", BATCH, batch()))).containsExactly("bugs");
        assertThat(fields(web.json("POST", BATCH, "{}"))).containsExactly("bugs");
        String[] tooMany = IntStream.range(0, 101).mapToObj(i -> row(null, null, "Bug " + i)).toArray(String[]::new);
        assertThat(fields(web.json("POST", BATCH, batch(tooMany)))).containsExactly("bugs");
        assertThat(bugListRows()).hasSize(5);
        String[] hundred = IntStream.range(0, 100).mapToObj(i -> row(null, null, "Bug " + i)).toArray(String[]::new);
        assertThat(web.json("POST", BATCH, batch(hundred)).status()).isEqualTo(200);
    }

    @Test
    void anEditedRowNamesABugThatExistsOnceWithTheVersionItRead() {
        loginAsScooby();
        int two = version(2);

        assertThat(fields(web.json("POST", BATCH, batch(row(2, null, "No version"))))).containsExactly("bugs[0].version");
        Page unknown = web.json("POST", BATCH, batch(row(999, 0, "Nobody")));
        assertThat(fields(unknown)).containsExactly("bugs[0].id");
        assertThat(unknown.body()).contains("999");
        assertThat(fields(web.json("POST", BATCH, batch(row(2, two, "Once"), row(2, two, "Twice")))))
                .containsExactly("bugs[1].id");
        assertThat(version(2)).isEqualTo(two);
    }

    @Test
    void oneStaleRowIsA409AndNoRowIsSaved() {
        loginAsScooby();
        int stale = version(3);
        assertThat(web.json("POST", BATCH, batch(row(3, stale, "Someone else first"))).status()).isEqualTo(200);

        Page refused = web.json("POST", BATCH, batch(row(2, version(2), "Would be fine"), row(null, null, "New"),
                row(3, stale, "Too late")));

        assertThat(refused.status()).as(refused.body()).isEqualTo(409);
        assertThat(refused.body()).contains("3");
        List<String> descriptions = bugListRows().stream().map(r -> String.join(" ", r)).collect(Collectors.toList());
        assertThat(descriptions).hasSize(5).noneMatch(d -> d.contains("Would be fine")).noneMatch(d -> d.contains("Too late"));
    }

    @Test
    void aDeletedComponentTheBugAlreadyHasIsKeptButNotGivenToAnother() {
        loginAsScooby();
        web.get(AdministerController.COMPONENTS).formFor("AdministerComponents.action").add("deleteIds", "2").submit("save");
        String keeps = """
                {"id": 1, "version": %d, "componentId": 2, "ownerId": 4, "priority": "Low",
                 "shortDescription": "Still component 2", "longDescription": "%s"}""".formatted(version(1), LONG);

        Page kept = web.json("POST", BATCH, batch(keeps));

        assertThat(kept.status()).as(kept.body()).isEqualTo(200);
        assertThat(json(kept).get("bugs").get(0).get("component").get("id").asInt()).isEqualTo(2);
        String gives = """
                {"componentId": 2, "ownerId": 4, "priority": "Low", "shortDescription": "New",
                 "longDescription": "%s"}""".formatted(LONG);
        assertThat(fields(web.json("POST", BATCH, batch(gives)))).containsExactly("bugs[0].componentId");
    }

    @Test
    void aBatchNeedsTheCsrfHeader() {
        loginAsScooby();

        Page refused = web.jsonWithoutToken("POST", BATCH, batch(row(null, null, "Forged")));

        assertThat(refused.status()).isEqualTo(403);
        assertThat(bugListRows()).hasSize(5);
    }
}
