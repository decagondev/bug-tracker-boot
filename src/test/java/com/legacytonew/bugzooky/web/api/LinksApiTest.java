package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W21.S4 (US-41, ADR-023): links between bugs. A link joins two bugs as a duplicate, a blocker or a relation,
 * and each bug sees it from its side: "duplicateOf" and "duplicatedBy", "blocks" and "blockedBy",
 * "relatedTo". Marking a bug a duplicate closes it, as a save does. Adding or removing a link is in the
 * history of the bug it was done from.
 */
class LinksApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String BUGS = ApiPaths.BASE + "/bugs";

    private static JsonNode json(Page page) {
        assertThat(page.status()).as(page.body()).isLessThan(300);
        return JSON.readTree(page.body());
    }

    private Page link(int bug, String kind, Object other) {
        return web.json("POST", BUGS + "/" + bug + "/links",
                "{\"kind\": " + JSON.writeValueAsString(kind) + ", \"bugId\": " + JSON.writeValueAsString(other) + "}");
    }

    private List<String> links(int bug) {
        return json(web.get(BUGS + "/" + bug + "/links")).valueStream()
                .map(l -> l.get("kind").asString() + " #" + l.get("bug").get("id").asInt() + " "
                        + l.get("bug").get("status").asString())
                .toList();
    }

    private List<String> changes(int bug) {
        return json(web.get(BUGS + "/" + bug + "/history")).valueStream()
                .flatMap(c -> c.get("changes").valueStream())
                .map(f -> f.get("field").asString() + ": " + (f.get("from").isNull() ? "none" : f.get("from").asString())
                        + " -> " + (f.get("to").isNull() ? "none" : f.get("to").asString()))
                .toList();
    }

    private static void assertProblem(Page page, int status, String field) {
        assertThat(page.status()).as(page.body()).isEqualTo(status);
        assertThat(page.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        if (field != null) {
            assertThat(page.body()).contains("\"field\":\"" + field + "\"");
        }
    }

    @Test
    void aBugHasNoLinksAtFirst() {
        loginAsScooby();
        assertThat(links(2)).isEmpty();
    }

    @Test
    void aLinkIsSeenFromBothSidesInOrder() {
        loginAsScooby();

        Page added = link(1, "blocks", 2);
        link(1, "relatedTo", 3);
        link(4, "blocks", 1);

        assertThat(added.status()).isEqualTo(201);
        JsonNode one = json(added);
        assertThat(one.get("kind").asString()).isEqualTo("blocks");
        assertThat(one.get("bug").get("shortDescription").asString()).isEqualTo("Three bugs?  This is just getting out of hand.");
        assertThat(links(1)).containsExactly("blocks #2 New", "blockedBy #4 New", "relatedTo #3 New");
        assertThat(links(2)).containsExactly("blockedBy #1 Assigned");
        assertThat(links(3)).containsExactly("relatedTo #1 Assigned");
    }

    @Test
    void markingABugADuplicateClosesItAsASaveDoesAndBothHistoriesSaySo() {
        loginAsScooby();
        JsonNode before = json(web.get(BUGS + "/3"));

        JsonNode added = json(link(3, "duplicateOf", 2));

        assertThat(added.get("kind").asString()).isEqualTo("duplicateOf");
        JsonNode after = json(web.get(BUGS + "/3"));
        assertThat(after.get("status").asString()).isEqualTo("Closed");
        assertThat(after.get("version").asInt()).isEqualTo(before.get("version").asInt() + 1);
        assertThat(links(3)).containsExactly("duplicateOf #2 New");
        assertThat(links(2)).containsExactly("duplicatedBy #3 Closed");
        assertThat(changes(3)).containsExactly("link: none -> Duplicate of #2", "status: New -> Closed");
    }

    @Test
    void sayingAnotherBugDuplicatesThisOneClosesThatOne() {
        loginAsScooby();

        link(2, "duplicatedBy", 3);

        assertThat(json(web.get(BUGS + "/3")).get("status").asString()).isEqualTo("Closed");
        assertThat(json(web.get(BUGS + "/2")).get("status").asString()).isEqualTo("New");
        assertThat(changes(2)).containsExactly("link: none -> Duplicated by #3");
        assertThat(changes(3)).containsExactly("status: New -> Closed");
    }

    @Test
    void aClosedBugMarkedADuplicateStaysAsItWas() {
        loginAsScooby();
        int first = json(link(4, "duplicateOf", 2)).get("id").asInt();
        web.json("DELETE", BUGS + "/4/links/" + first, "");
        JsonNode before = json(web.get(BUGS + "/4"));

        link(4, "duplicateOf", 3);

        assertThat(json(web.get(BUGS + "/4")).get("version")).isEqualTo(before.get("version"));
        assertThat(changes(4)).containsExactly("link: none -> Duplicate of #2", "status: New -> Closed",
                "link: Duplicate of #2 -> none", "link: none -> Duplicate of #3");
    }

    @Test
    void removingALinkFromEitherSideRecordsItAndLeavesTheStatus() {
        loginAsScooby();
        int id = json(link(3, "duplicateOf", 2)).get("id").asInt();

        Page removed = web.json("DELETE", BUGS + "/2/links/" + id, "");

        assertThat(removed.status()).isEqualTo(204);
        assertThat(links(3)).isEmpty();
        assertThat(links(2)).isEmpty();
        assertThat(json(web.get(BUGS + "/3")).get("status").asString()).isEqualTo("Closed");
        assertThat(changes(2)).containsExactly("link: Duplicated by #3 -> none");
    }

    @Test
    void aLinkThatCantBeMadeIsRefused() {
        loginAsScooby();
        link(1, "relatedTo", 2);
        link(3, "duplicateOf", 1);

        assertProblem(link(1, "blocks", 2), 400, "bugId");
        assertProblem(link(2, "blockedBy", 1), 400, "bugId");
        assertProblem(link(1, "blocks", 1), 400, "bugId");
        assertProblem(link(1, "blocks", 99), 400, "bugId");
        assertProblem(link(1, "blocks", null), 400, "bugId");
        assertProblem(link(1, "fixes", 4), 400, "kind");
        assertProblem(link(1, null, 4), 400, "kind");
        assertProblem(link(3, "duplicateOf", 4), 400, "kind");
        assertProblem(link(4, "duplicatedBy", 3), 400, "kind");
        assertProblem(link(99, "blocks", 1), 404, null);
        assertProblem(web.json("DELETE", BUGS + "/4/links/0", ""), 404, null);
        assertProblem(web.json("DELETE", BUGS + "/1/links/77", ""), 404, null);
        assertThat(links(1)).containsExactly("duplicatedBy #3 Closed", "relatedTo #2 New");
    }

    @Test
    void theListNamesTheOpenBugsThatBlockEachBug() {
        loginAsScooby();
        link(1, "blocks", 2);
        link(4, "blocks", 2);
        link(3, "blocks", 2);
        link(3, "duplicateOf", 1);
        link(2, "blocks", 0);

        JsonNode items = json(web.get(BUGS + "?sort=id")).get("items");

        assertThat(items.valueStream().map(b -> b.get("id").asInt() + "=" + b.get("blockedBy")).toList())
                .containsExactly("0=[2]", "1=[]", "2=[1,4]", "3=[]", "4=[]");
    }

    @Test
    void someoneNotSignedInMayNotLink() {
        assertProblem(link(1, "blocks", 2), 401, null);
    }
}
