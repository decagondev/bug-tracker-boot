package com.legacytonew.bugzooky.smoke;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.WebClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.Timeout;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The ten smoke checks (quality-strategy §5): does the app start and does the critical path work,
 * including the negative paths a happy-path check would miss (BUG-008).
 *
 * <p>Written once, run two ways: {@link EmbeddedSmokeTest} against the app this build starts, and
 * {@link RemoteSmokeTest} against any running instance ({@code scripts/smoke.ps1} / {@code .sh}).
 * Since W9.S4 they ask for what the React app asks for: its page and scripts, then the API with the
 * session cookie and the CSRF header. They log in as {@link #account()}: the seed user {@code scooby}
 * unless the run names another (W9.S7; production has no seed).
 *
 * <p>Writes: S7 edits a bug and restores it. S8 adds an attachment, which nothing can delete; it stays
 * behind on a remote instance. Read-only mode ({@code smoke.readOnly=true}) skips S7 and S8, and
 * expects no data: where there is no bug or no component yet, as in a new production, the checks that
 * need one are skipped (S6) or pass without it (S4, S5, S9). With writes allowed the instance is a
 * seeded one, and missing data fails.
 */
@Tag("smoke")
@TestMethodOrder(MethodOrderer.DisplayName.class)
@Timeout(value = 10, unit = TimeUnit.SECONDS)
public abstract class SmokeChecks {

    private static final String API = "/api/v1";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Pattern SCRIPT = Pattern.compile("<script[^>]* src=\"([^\"]+)\"");
    private static final byte[] ATTACHMENT = "smoke check attachment\n".getBytes(StandardCharsets.UTF_8);

    protected WebClient web;

    /** The context root under test, e.g. {@code http://localhost:8080/examples}. */
    protected abstract URI target();

    /** False skips the checks that change data (S7, S8), and lets the instance hold no bugs or components. */
    protected abstract boolean writesAllowed();

    /** Who the checks log in as: the seed user, unless a run against a real environment names its own. */
    protected SmokeAccount account() {
        return SmokeAccount.SEED;
    }

    @BeforeEach
    void freshSession() {
        web = new WebClient(target());
    }

    @Test
    @DisplayName("S01 entry URL leads to the app's login, and the app's scripts load")
    void s01EntryUrlLeadsToTheAppsLogin() {
        Page page = web.follow(web.get("/"));

        assertThat(page.status()).as(page.toString()).isEqualTo(200);
        assertThat(page.uri().getPath()).endsWith("/app/login");
        assertThat(page.body()).as("the app's page").contains("<div id=\"root\">");
        List<String> scripts = SCRIPT.matcher(page.body()).results().map(m -> m.group(1)).toList();
        assertThat(scripts).as("the page's scripts").isNotEmpty();
        assertThat(scripts).allSatisfy(src -> assertThat(web.get(page.uri().resolve(src).toString()).status()).as(src).isEqualTo(200));
    }

    @Test
    @DisplayName("S02 the API refuses a read without a session with a 401 problem")
    void s02TheApiNeedsALogin() {
        Page bug = web.get(API + "/bugs/1");

        assertThat(bug.status()).as(bug.toString()).isEqualTo(401);
        assertThat(bug.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        assertThat(bug.body()).doesNotContain("shortDescription");
    }

    @Test
    @DisplayName("S03 wrong password is refused and gives no session")
    void s03WrongPasswordIsRefused() {
        Page login = loginAs(account().username(), "not-the-password-" + System.nanoTime());

        assertThat(login.status()).as(login.toString()).isEqualTo(401);
        // DEV-037: one message, whether the name is unknown or the password wrong.
        assertThat(JSON.readTree(login.body()).get("detail").asString()).isEqualTo("The username or password is wrong.");
        assertThat(web.get(API + "/auth/me").status()).as("still not logged in").isEqualTo(401);
    }

    @Test
    @DisplayName("S04 valid login lists the bugs")
    void s04LoginListsTheBugs() {
        login();
        Page list = web.get(API + "/bugs?sort=id&size=100");

        assertThat(list.status()).as(list.toString()).isEqualTo(200);
        JsonNode items = JSON.readTree(list.body()).get("items");
        assertThat(items.isArray()).as("the list of bugs").isTrue();
        if (writesAllowed()) {
            assertThat(items.size()).as("bugs listed").isPositive();
        }
        assertThat(items).allSatisfy(bug -> assertThat(bug.get("shortDescription").asString()).isNotBlank());
        assertThat(JSON.readTree(web.get(API + "/auth/me").body()).get("username").asString()).isEqualTo(account().username());
    }

    @Test
    @DisplayName("S05 the form's choices are offered: components, owners, priorities, statuses")
    void s05TheFormsChoicesAreOffered() {
        login();

        for (String choices : List.of("/components", "/people", "/priorities", "/statuses")) {
            Page answer = web.get(API + choices);
            assertThat(answer.status()).as(answer.toString()).isEqualTo(200);
            JsonNode offered = JSON.readTree(answer.body());
            assertThat(offered.isArray()).as(choices).isTrue();
            if (writesAllowed() || !choices.equals("/components")) {
                assertThat(offered.size()).as(choices).isPositive();
            }
        }
        assertThat(web.get(API + "/priorities").body()).contains("Blocker");
    }

    @Test
    @DisplayName("S06 save with a missing required field names the field and saves nothing")
    void s06MissingRequiredFieldIsNamed() {
        login();
        assumeTrue(writesAllowed() || hasABug(), "no bug to try it on yet");
        JsonNode bug = bug(firstBugId());
        ObjectNode change = changeOf(bug);
        change.put("shortDescription", "");

        Page refused = web.json("PUT", API + "/bugs/" + bug.get("id").asInt(), change.toString());

        assertThat(refused.status()).as(refused.toString()).isEqualTo(400);
        assertThat(JSON.readTree(refused.body()).get("errors").findValuesAsString("field")).contains("shortDescription");
        assertThat(bug(bug.get("id").asInt()).get("shortDescription")).isEqualTo(bug.get("shortDescription"));
    }

    @Test
    @DisplayName("S07 valid edit saves, shows on the list, and is restored")
    void s07EditSavesAndIsRestored() {
        assumeTrue(writesAllowed(), "read-only smoke run");
        login();
        JsonNode bug = bug(firstBugId());
        int id = bug.get("id").asInt();
        String edited = "Smoke check " + System.currentTimeMillis();
        ObjectNode change = changeOf(bug);
        change.put("shortDescription", edited);

        Page saved = web.json("PUT", API + "/bugs/" + id, change.toString());
        try {
            assertThat(saved.status()).as(saved.toString()).isEqualTo(200);
            assertThat(web.get(API + "/bugs?sort=id&size=100").body()).contains(edited);
        } finally {
            Page restored = web.json("PUT", API + "/bugs/" + id, changeOf(bug(id))
                    .put("shortDescription", bug.get("shortDescription").asString()).toString());
            assertThat(restored.status()).as("restored " + restored).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("S08 attachment upload and download round-trip byte for byte")
    void s08AttachmentRoundTrip() {
        assumeTrue(writesAllowed(), "read-only smoke run");
        login();
        int id = firstBugId();

        Page uploaded = web.upload(API + "/bugs/" + id + "/attachments", "file", "smoke.txt", "text/plain", ATTACHMENT, true);
        assertThat(uploaded.status()).as(uploaded.toString()).isEqualTo(201);
        int index = JSON.readTree(uploaded.body()).get("index").asInt();

        Page download = web.get(API + "/bugs/" + id + "/attachments/" + index);
        assertThat(download.status()).as(download.toString()).isEqualTo(200);
        assertThat(download.bytes()).isEqualTo(ATTACHMENT);
    }

    @Test
    @DisplayName("S09 the admin lists have the people and the components")
    void s09AdminListsPeopleAndComponents() {
        login();

        assertThat(JSON.readTree(web.get(API + "/people").body()).findValuesAsString("username")).as("people").contains(account().username());
        JsonNode components = JSON.readTree(web.get(API + "/components").body());
        assertThat(components.isArray()).as("components").isTrue();
        if (writesAllowed()) {
            assertThat(components.size()).as("components").isPositive();
        }
        assertThat(web.get(API + "/people").body()).as("no password leaves the server").doesNotContain("password");
    }

    @Test
    @DisplayName("S10 logout ends the session")
    void s10LogoutEndsSession() {
        login();
        assertThat(web.get(API + "/auth/me").status()).as("logged in").isEqualTo(200);

        Page out = web.json("POST", API + "/auth/logout", "");
        assertThat(out.status()).as(out.toString()).isEqualTo(204);
        assertThat(web.get(API + "/auth/me").status()).as("logged out").isEqualTo(401);
    }

    private Page loginAs(String username, String password) {
        return web.json("POST", API + "/auth/login", JSON.createObjectNode().put("username", username).put("password", password).toString());
    }

    private void login() {
        Page result = loginAs(account().username(), account().password());
        assertThat(result.status()).as("login as " + account().username() + ": " + result).isEqualTo(200);
    }

    private boolean hasABug() {
        return !JSON.readTree(web.get(API + "/bugs?sort=id&size=1").body()).get("items").isEmpty();
    }

    private int firstBugId() {
        return JSON.readTree(web.get(API + "/bugs?sort=id&size=1").body()).get("items").get(0).get("id").asInt();
    }

    private JsonNode bug(int id) {
        Page bug = web.get(API + "/bugs/" + id);
        assertThat(bug.status()).as(bug.toString()).isEqualTo(200);
        return JSON.readTree(bug.body());
    }

    /** The body that saves a bug as it is: its fields, its component's and owner's ids, and its version. */
    private static ObjectNode changeOf(JsonNode bug) {
        ObjectNode change = JSON.createObjectNode();
        for (String field : List.of("shortDescription", "longDescription", "status", "priority", "dueDate", "percentComplete", "version")) {
            change.set(field, bug.get(field));
        }
        change.set("componentId", bug.path("component").get("id"));
        change.set("ownerId", bug.path("owner").get("id"));
        return change;
    }
}
