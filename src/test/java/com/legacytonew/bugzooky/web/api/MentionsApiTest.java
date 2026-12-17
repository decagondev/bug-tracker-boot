package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W22.S3 (US-42, ADR-024): an {@code @username} in a comment notifies that person, watching or not, once, as a
 * mention; so does one an edit adds. Owners in the seed: 0 daphne, 1 velma, 2 shaggy, 3 scooby, 4 fred.
 */
class MentionsApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String API = ApiPaths.BASE;

    private void signInAs(String username) {
        startNewSession();
        assertThat(loginAs(username, username).status()).isEqualTo(200);
    }

    private List<String> mine() {
        Page page = web.get(API + "/notifications");
        assertThat(page.status()).isEqualTo(200);
        return JSON.readTree(page.body()).get("items").valueStream()
                .map(n -> n.get("kind").asString() + " #" + n.get("bug").get("id").asInt() + " by "
                        + n.get("actor").get("username").asString())
                .toList();
    }

    private int comment(int bug, String text) {
        Page page = web.json("POST", API + "/bugs/" + bug + "/comments", JSON.writeValueAsString(java.util.Map.of("text", text)));
        assertThat(page.status()).as(page.body()).isEqualTo(201);
        JsonNode added = JSON.readTree(page.body());
        return added.get("id").asInt();
    }

    @Test
    void aMentionNotifiesThatPersonOnceWatchingOrNotAndNamesIgnoreCase() {
        loginAsScooby();
        comment(2, "@Velma, @shaggy and @fred.: have a look. Not you, @nobody, nor me @scooby; mail@daphne is no mention.");

        signInAs("velma");
        assertThat(mine()).containsExactly("mention #2 by scooby");
        signInAs("shaggy");
        assertThat(mine()).containsExactly("mention #2 by scooby");
        signInAs("fred");
        assertThat(mine()).containsExactly("mention #2 by scooby");
        signInAs("daphne");
        assertThat(mine()).isEmpty();
        signInAs("scooby");
        assertThat(mine()).isEmpty();
    }

    @Test
    void anEditNotifiesOnlyThoseItMentionsAnew() {
        loginAsScooby();
        int id = comment(3, "Over to @velma");

        assertThat(web.json("PUT", API + "/bugs/3/comments/" + id, "{\"text\": \"Over to @velma and @daphne\"}").status())
                .isEqualTo(200);

        signInAs("velma");
        assertThat(mine()).containsExactly("mention #3 by scooby");
        signInAs("daphne");
        assertThat(mine()).containsExactly("mention #3 by scooby");
    }

    @Test
    void aDeletedPersonIsNoMention() {
        loginAsScooby();
        assertThat(web.json("POST", API + "/people/batch", "{\"delete\": [5]}").status()).isEqualTo(200);
        comment(2, "Ask @fred");

        signInAs("shaggy");
        assertThat(mine()).containsExactly("comment #2 by scooby");
    }
}
