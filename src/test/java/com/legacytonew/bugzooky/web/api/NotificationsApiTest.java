package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W22.S2 (US-42, ADR-024): a change or a comment on a bug notifies everyone who watches it but whoever made
 * it; each person lists theirs, newest first, with how many are unread, and marks them read. Owners in the
 * seed: 0 daphne, 1 velma, 2 shaggy, 3 scooby, 4 fred.
 */
class NotificationsApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String API = ApiPaths.BASE;

    private static JsonNode json(Page page) {
        assertThat(page.status()).as(page.body()).isEqualTo(200);
        return JSON.readTree(page.body());
    }

    private void signInAs(String username) {
        startNewSession();
        assertThat(loginAs(username, username).status()).isEqualTo(200);
    }

    private static List<String> items(JsonNode notifications) {
        return notifications.get("items").valueStream()
                .map(n -> n.get("kind").asString() + " #" + n.get("bug").get("id").asInt() + " by "
                        + n.get("actor").get("username").asString() + (n.get("read").asBoolean() ? " read" : ""))
                .toList();
    }

    private JsonNode mine() {
        return json(web.get(API + "/notifications"));
    }

    private void comment(int bug, String text) {
        assertThat(web.json("POST", API + "/bugs/" + bug + "/comments", "{\"text\": \"" + text + "\"}").status())
                .isEqualTo(201);
    }

    private void label(int bug, String name) {
        assertThat(web.json("PUT", API + "/bugs/" + bug + "/labels", "{\"labels\": [\"" + name + "\"]}").status())
                .isEqualTo(200);
    }

    @Test
    void aCommentAndAChangeNotifyTheWatchersNewestFirstButNotWhoeverMadeThem() {
        loginAsScooby();
        comment(2, "Seen it.");
        label(2, "ui");
        assertThat(items(mine())).isEmpty();

        signInAs("shaggy");
        JsonNode shaggy = mine();

        assertThat(shaggy.get("unread").asInt()).isEqualTo(2);
        assertThat(items(shaggy)).containsExactly("change #2 by scooby", "comment #2 by scooby");
        JsonNode first = shaggy.get("items").get(0);
        assertThat(first.get("bug").get("shortDescription").asString())
                .isEqualTo("Three bugs?  This is just getting out of hand.");
        assertThat(first.get("createdDate").asString()).endsWith("Z");
        signInAs("velma");
        assertThat(items(mine())).isEmpty();
    }

    @Test
    void notificationsAreMarkedReadOneByOneOrAllAtOnce() {
        loginAsScooby();
        comment(2, "One.");
        comment(2, "Two.");
        signInAs("shaggy");
        int newest = mine().get("items").get(0).get("id").asInt();

        JsonNode one = json(web.json("POST", API + "/notifications/read", "{\"ids\": [" + newest + ", 999]}"));

        assertThat(one.get("unread").asInt()).isEqualTo(1);
        assertThat(items(one)).containsExactly("comment #2 by scooby read", "comment #2 by scooby");
        JsonNode all = json(web.json("POST", API + "/notifications/read", "{}"));
        assertThat(all.get("unread").asInt()).isZero();
        assertThat(items(mine())).containsExactly("comment #2 by scooby read", "comment #2 by scooby read");
    }

    @Test
    void someoneWhoStoppedWatchingHearsNothingAndSomeoneWhoWatchesHears() {
        signInAs("shaggy");
        web.json("DELETE", API + "/bugs/2/watch", "");
        web.json("PUT", API + "/bugs/0/watch", "");

        signInAs("scooby");
        comment(2, "Anyone?");
        label(0, "ui");

        signInAs("shaggy");
        assertThat(items(mine())).containsExactly("change #0 by scooby");
        signInAs("daphne");
        assertThat(items(mine())).containsExactly("change #0 by scooby");
    }

    @Test
    void anotherPersonsNotificationsAreNotTheirsToMark() {
        loginAsScooby();
        comment(2, "Mine to see.");
        signInAs("shaggy");
        int id = mine().get("items").get(0).get("id").asInt();

        signInAs("velma");
        web.json("POST", API + "/notifications/read", "{\"ids\": [" + id + "]}");

        signInAs("shaggy");
        assertThat(mine().get("unread").asInt()).isEqualTo(1);
    }

    @Test
    void someoneNotSignedInHasNone() {
        assertThat(web.get(API + "/notifications").status()).isEqualTo(401);
        assertThat(web.json("POST", API + "/notifications/read", "{}").status()).isEqualTo(401);
    }
}
