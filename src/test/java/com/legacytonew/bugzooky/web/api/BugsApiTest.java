package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** W6.S3: {@code GET /api/v1/bugs} (filtered, sorted, paged) and {@code GET /api/v1/bugs/{id}}. */
class BugsApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private JsonNode get(String pathAndQuery) {
        Page page = web.get(ApiPaths.BASE + pathAndQuery);
        assertThat(page.status()).as(pathAndQuery + " " + page.body()).isEqualTo(200);
        return JSON.readTree(page.body());
    }

    private static List<Integer> ids(JsonNode page) {
        return page.get("items").valueStream().map(b -> b.get("id").asInt()).toList();
    }

    @Test
    void theListGivesTheFirstPageOfEveryBugById() {
        loginAsScooby();

        JsonNode page = get("/bugs");

        assertThat(ids(page)).containsExactly(0, 1, 2, 3, 4);
        assertThat(page.get("page").asInt()).isZero();
        assertThat(page.get("size").asInt()).isEqualTo(20);
        assertThat(page.get("totalItems").asInt()).isEqualTo(5);
        assertThat(page.get("totalPages").asInt()).isEqualTo(1);
        JsonNode first = page.get("items").get(0);
        assertThat(first.get("shortDescription").asString()).isEqualTo("First ever bug in the system.");
        assertThat(first.get("status").asString()).isEqualTo("Resolved");
        assertThat(first.get("priority").asString()).isEqualTo("High");
        assertThat(first.get("component").get("name").asString()).isEqualTo("Component 0");
        assertThat(first.get("owner").get("username").asString()).isEqualTo("daphne");
        assertThat(first.get("openDate").asString()).matches("\\d{4}-\\d{2}-\\d{2}T.*Z");
        assertThat(first.has("longDescription")).as("the list leaves the long text out").isFalse();
    }

    @Test
    void filtersSortAndPagesAreTakenFromTheQuery() {
        loginAsScooby();

        assertThat(ids(get("/bugs?status=New"))).containsExactly(2, 3, 4);
        assertThat(ids(get("/bugs?status=New&status=Resolved&priority=High"))).containsExactly(0, 2);
        assertThat(ids(get("/bugs?componentId=2"))).containsExactly(1, 4);
        assertThat(ids(get("/bugs?ownerId=4"))).containsExactly(1);
        // W20.S2: the long descriptions count too; bug 4's short one lacks the word, its long one has it.
        assertThat(ids(get("/bugs?q=BUG"))).containsExactly(0, 1, 2, 3, 4);
        assertThat(ids(get("/bugs?sort=priority"))).containsExactly(1, 4, 3, 0, 2);
        assertThat(ids(get("/bugs?sort=id,desc"))).containsExactly(4, 3, 2, 1, 0);
        assertThat(ids(get("/bugs?sort=id,asc"))).containsExactly(0, 1, 2, 3, 4);
        JsonNode second = get("/bugs?size=2&page=1");
        assertThat(ids(second)).containsExactly(2, 3);
        assertThat(second.get("totalPages").asInt()).isEqualTo(3);
    }

    @Test
    void aBadParameterIsA400Problem() {
        loginAsScooby();

        for (String query : List.of("status=Nope", "priority=Urgent", "sort=colour", "sort=id,sideways",
                "page=-1", "size=0", "size=101", "page=x", "componentId=x")) {
            Page refused = web.get(ApiPaths.BASE + "/bugs?" + query);
            assertThat(refused.status()).as(query + " " + refused.body()).isEqualTo(400);
            assertThat(refused.header("Content-Type")).as(query)
                    .hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        }
        assertThat(web.get(ApiPaths.BASE + "/bugs?sort=colour").body()).contains("colour");
    }

    /** BUG-100: a parameter sent more than once that can't be read named a Java object instead of its values. */
    @Test
    void BUG100_aRepeatedParameterThatCantBeReadIsNamedByItsValues() {
        loginAsScooby();

        Page status = web.get(ApiPaths.BASE + "/bugs?status=New&status=Bogus");
        Page page = web.get(ApiPaths.BASE + "/bugs?page=x&page=1");

        assertThat(status.status()).isEqualTo(400);
        assertThat(JSON.readTree(status.body()).get("detail").asString())
                .isEqualTo("Failed to convert 'status' with value: 'New,Bogus'");
        assertThat(JSON.readTree(page.body()).get("detail").asString())
                .isEqualTo("Failed to convert 'page' with value: 'x,1'");
    }

    /** BUG-101: an empty item in a list of statuses or priorities was a 500; it is left out, as an empty list is. */
    @Test
    void BUG101_anEmptyItemInAListIsLeftOut() {
        loginAsScooby();

        assertThat(ids(get("/bugs?status=New,,Resolved"))).containsExactly(0, 2, 3, 4);
        assertThat(ids(get("/bugs?status=,New"))).containsExactly(2, 3, 4);
        assertThat(ids(get("/bugs?status=New&status="))).containsExactly(2, 3, 4);
        assertThat(ids(get("/bugs?priority=High,"))).containsExactly(0, 2);
    }

    @Test
    void oneBugHasItsLongTextVersionAndAttachments() {
        loginAsScooby();

        JsonNode bug = get("/bugs/1");

        assertThat(bug.get("id").asInt()).isEqualTo(1);
        assertThat(bug.get("shortDescription").asString()).isEqualTo("Another bug!  Oh no!.");
        assertThat(bug.get("longDescription").asString()).isEqualTo("How terrible - I found another bug.");
        assertThat(bug.get("version").isNumber()).isTrue();
        assertThat(bug.get("owner").get("username").asString()).isEqualTo("velma");
        assertThat(bug.get("attachments").isArray()).isTrue();
        assertThat(bug.get("dueDate").isNull()).isTrue();
        assertThat(bug.get("percentComplete").isNull()).isTrue();
    }

    /** BUG-102: a whole number sent with a fraction, such as an owner id of 2.7, was cut to 2 and saved. */
    @Test
    void BUG102_aWholeNumberWithAFractionIsRefused() {
        loginAsScooby();

        Page filed = web.json("POST", ApiPaths.BASE + "/bugs", """
                {"shortDescription": "a", "longDescription": "b", "ownerId": 2.7}""");

        assertThat(filed.status()).as(filed.body()).isEqualTo(400);
        assertThat(JSON.readTree(filed.body()).get("errors").toString())
                .isEqualTo("[{\"field\":\"ownerId\",\"message\":\"can't be read as a whole number: 2.7\"}]");
        // Jackson goes by how the number is written: with a point or an exponent, it isn't whole.
        assertThat(errors("{\"shortDescription\": \"a\", \"longDescription\": \"b\", \"ownerId\": 2.0}"))
                .isEqualTo("[{\"field\":\"ownerId\",\"message\":\"can't be read as a whole number: 2.0\"}]");
        assertThat(errors("{\"shortDescription\": \"a\", \"longDescription\": \"b\", \"ownerId\": 1e10}"))
                .isEqualTo("[{\"field\":\"ownerId\",\"message\":\"can't be read as a whole number: 1.0E10\"}]");
    }

    private String errors(String body) {
        Page refused = web.json("POST", ApiPaths.BASE + "/bugs", body);
        assertThat(refused.status()).as(refused.body()).isEqualTo(400);
        return JSON.readTree(refused.body()).get("errors").toString();
    }

    /** BUG-103: a due date sent as a number was read as a count of days from 1970: 20261231 was in the year 57443. */
    @Test
    void BUG103_aDueDateSentAsANumberIsRefused() {
        loginAsScooby();

        Page filed = web.json("POST", ApiPaths.BASE + "/bugs", """
                {"shortDescription": "a", "longDescription": "b", "dueDate": 20261231}""");

        assertThat(filed.status()).as(filed.body()).isEqualTo(400);
        assertThat(JSON.readTree(filed.body()).get("errors").toString())
                .isEqualTo("[{\"field\":\"dueDate\",\"message\":\"can't be read as a date (yyyy-mm-dd)\"}]");
    }

    @Test
    void aSavedBugShowsItsDueDatePercentAndAttachment() {
        loginAsScooby();
        int version = get("/bugs/2").get("version").asInt();
        Page saved = web.json("PUT", ApiPaths.BASE + "/bugs/2", """
                {"shortDescription": "With a due date", "longDescription": "x", "dueDate": "2027-03-15",
                 "percentComplete": 0.25, "version": %d}""".formatted(version));
        assertThat(saved.status()).as(saved.body()).isEqualTo(200);
        assertThat(web.upload(ApiPaths.BASE + "/bugs/2/attachments", "file", "notes.txt", "text/plain", "hello".getBytes(), true)
                .status()).isEqualTo(201);

        JsonNode bug = get("/bugs/2");

        assertThat(bug.get("dueDate").asString()).isEqualTo("2027-03-15");
        assertThat(bug.get("percentComplete").asDouble()).isEqualTo(0.25);
        assertThat(bug.get("attachments").get(0).properties()).extracting(Map.Entry::getKey)
                .containsExactly("index", "name", "size", "contentType", "preview");
        assertThat(bug.get("attachments").get(0).get("index").asInt()).isZero();
        assertThat(bug.get("attachments").get(0).get("name").asString()).isEqualTo("notes.txt");
        assertThat(bug.get("attachments").get(0).get("size").asInt()).isEqualTo(5);
    }

    @Test
    void anUnknownBugIsA404Problem() {
        loginAsScooby();

        Page missing = web.get(ApiPaths.BASE + "/bugs/999");

        assertThat(missing.status()).isEqualTo(404);
        assertThat(missing.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        assertThat(missing.body()).contains("999");
    }

    @Test
    void theBugsNeedALogin() {
        assertThat(web.get(ApiPaths.BASE + "/bugs").status()).isEqualTo(401);
        assertThat(web.get(ApiPaths.BASE + "/bugs/1").status()).isEqualTo(401);
    }

    @Test
    void theContractDescribesTheBugs() {
        String contract = web.get(ApiPaths.OPENAPI).body();

        assertThat(contract).contains("\"/api/v1/bugs\"").contains("\"/api/v1/bugs/{id}\"")
                .contains("\"BugPageDto\"").contains("\"BugDto\"").contains("\"BugSummaryDto\"");
    }
}
