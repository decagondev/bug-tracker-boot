package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W20.S2 (US-40): the list's search {@code q} finds its words, case ignored, in a bug's short description, its
 * long description or any of its comments, alongside the other filters.
 */
class BugsSearchTextApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String BUGS = ApiPaths.BASE + "/bugs";

    private JsonNode json(Page page) {
        assertThat(page.status()).as(page.body()).isLessThan(300);
        return JSON.readTree(page.body());
    }

    private List<Integer> ids(String query) {
        return json(web.get(BUGS + "?" + query)).get("items").valueStream().map(b -> b.get("id").asInt()).toList();
    }

    @Test
    void findsWordsInTheLongDescriptionCaseIgnored() {
        loginAsScooby();

        // A word only this bug's long description has.
        int id = json(web.json("POST", BUGS, """
                {"shortDescription": "Plain title", "longDescription": "It crashes with a Zebra stripe pattern",
                 "priority": "Low", "status": "New"}""")).get("id").asInt();

        assertThat(ids("q=zebra")).containsExactly(id);
        assertThat(ids("q=ZEBRA%20STRIPE")).containsExactly(id);
    }

    @Test
    void findsWordsInAnyCommentAndKeepsTheOtherFilters() {
        loginAsScooby();
        json(web.json("POST", BUGS + "/2/comments", "{\"text\": \"Seen again after the Narwhal upgrade\"}"));

        assertThat(ids("q=narwhal")).containsExactly(2);
        assertThat(ids("q=narwhal&status=" + json(web.get(BUGS + "/2")).get("status").asString())).containsExactly(2);
        assertThat(ids("q=narwhal&status=Closed&status=Resolved&status=New&status=Assigned&priority=Trivial"))
                .doesNotContain(2);
    }

    @Test
    void stillFindsWordsInTheShortDescription() {
        loginAsScooby();

        assertThat(ids("q=fourth")).containsExactly(3);
    }
}
