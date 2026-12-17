package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W20.S1 (US-40): {@code GET /api/v1/bugs?reporterId=} lists the bugs this person filed, alongside the other
 * filters. The seeded bugs predate the reporter (ADR-022), so they match no one.
 */
class BugsReportedByApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String BUGS = ApiPaths.BASE + "/bugs";

    private JsonNode json(Page page) {
        assertThat(page.status()).as(page.body()).isLessThan(300);
        return JSON.readTree(page.body());
    }

    private int file(String shortDescription, String priority) {
        return json(web.json("POST", BUGS, """
                {"shortDescription": "%s", "longDescription": "Filed to test the filter",
                 "priority": "%s", "status": "New"}""".formatted(shortDescription, priority))).get("id").asInt();
    }

    private List<Integer> ids(String query) {
        return json(web.get(BUGS + "?" + query)).get("items").valueStream().map(b -> b.get("id").asInt()).toList();
    }

    @Test
    void listsOnlyTheBugsThisPersonFiled() {
        loginAsScooby();
        int mine = file("Filed by Scooby", "Low");
        int alsoMine = file("Also filed by Scooby", "High");

        assertThat(ids("reporterId=0")).containsExactly(mine, alsoMine);
        assertThat(ids("reporterId=0&priority=High")).containsExactly(alsoMine);
        assertThat(ids("reporterId=1")).isEmpty();
    }

    @Test
    void aReporterIdThatIsNotANumberIsA400Problem() {
        loginAsScooby();

        Page refused = web.get(BUGS + "?reporterId=abc");

        assertThat(refused.status()).isEqualTo(400);
        assertThat(refused.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
    }
}
