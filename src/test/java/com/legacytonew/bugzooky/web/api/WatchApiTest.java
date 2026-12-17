package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W22.S1 (US-42, ADR-024): watching a bug. The reporter, the owner and everyone who has commented watch it;
 * anyone signed in can watch it too, or stop, which holds even for its owner until they watch again. The seed
 * bugs' owners: 0 daphne, 1 velma, 2 shaggy, 3 scooby, 4 fred; none has a reporter.
 */
class WatchApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String BUGS = ApiPaths.BASE + "/bugs";

    private static String seen(Page page) {
        assertThat(page.status()).as(page.body()).isEqualTo(200);
        JsonNode watch = JSON.readTree(page.body());
        return watch.get("watching").asBoolean() + " " + watch.get("watchers").valueStream()
                .map(p -> p.get("username").asString()).toList();
    }

    private String watch(int bug) {
        return seen(web.get(BUGS + "/" + bug + "/watch"));
    }

    @Test
    void theOwnerWatchesTheirBugAndOthersDoNot() {
        loginAsScooby();

        assertThat(watch(3)).isEqualTo("true [scooby]");
        assertThat(watch(2)).isEqualTo("false [shaggy]");
    }

    @Test
    void someoneWhoCommentsWatches() {
        loginAsScooby();

        web.json("POST", BUGS + "/2/comments", "{\"text\": \"Seen it too.\"}");

        assertThat(watch(2)).isEqualTo("true [scooby, shaggy]");
    }

    @Test
    void anyoneCanWatchABugAndItLasts() {
        loginAsScooby();

        assertThat(seen(web.json("PUT", BUGS + "/1/watch", ""))).isEqualTo("true [scooby, velma]");
        assertThat(seen(web.json("PUT", BUGS + "/1/watch", ""))).isEqualTo("true [scooby, velma]");
        assertThat(watch(1)).isEqualTo("true [scooby, velma]");
    }

    @Test
    void stoppingHoldsEvenForTheOwnerAndACommentUntilTheyWatchAgain() {
        loginAsScooby();

        assertThat(seen(web.json("DELETE", BUGS + "/3/watch", ""))).isEqualTo("false []");
        web.json("POST", BUGS + "/3/comments", "{\"text\": \"Still looking.\"}");
        assertThat(watch(3)).isEqualTo("false []");
        assertThat(seen(web.json("PUT", BUGS + "/3/watch", ""))).isEqualTo("true [scooby]");
    }

    @Test
    void whoeverFilesABugWatchesItAndSoDoesANewOwner() {
        loginAsScooby();
        Page filed = web.json("POST", BUGS, """
                {"shortDescription": "Watch me", "longDescription": "Filed to be watched.", "status": "New",
                 "priority": "Low", "componentId": 0, "ownerId": 5}""");
        int id = JSON.readTree(filed.body()).get("id").asInt();

        assertThat(watch(id)).isEqualTo("true [scooby, fred]");
    }

    @Test
    void anUnknownBugIsNotFoundAndSomeoneNotSignedInMayNotWatch() {
        Page anonymous = web.get(BUGS + "/1/watch");
        assertThat(anonymous.status()).isEqualTo(401);

        loginAsScooby();
        for (Page page : List.of(web.get(BUGS + "/99/watch"), web.json("PUT", BUGS + "/99/watch", ""),
                web.json("DELETE", BUGS + "/99/watch", ""))) {
            assertThat(page.status()).as(page.body()).isEqualTo(404);
            assertThat(page.header("Content-Type"))
                    .hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        }
    }
}
