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
 * session cookie and the CSRF header. They assume the seed user {@code scooby} exists.
 *
 * <p>Writes: S7 edits a bug and restores it. S8 adds an attachment, which nothing can delete; it stays
 * behind on a remote instance. Read-only mode ({@code smoke.readOnly=true}) skips S7 and S8.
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

    /** False skips the checks that change data (S7, S8). */
    protected abstract boolean writesAllowed();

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
        Page login = loginAs("scooby", "not-the-password");

        assertThat(login.status()).as(login.toString()).isEqualTo(401);
        // DEV-037: one message, whether the name is unknown or the password wrong.
        assertThat(JSON.readTree(login.body()).get("detail").asString()).isEqualTo("The username or password is wrong.");
        assertThat(web.get(API + "/auth/me").status()).as("still not logged in").isEqualTo(401);
    }

    @Test
    @DisplayName("S04 valid login lists the bugs")
    void s04LoginListsTheBugs() {
        loginAsScooby();
        Page list = web.get(API + "/bugs?sort=id&size=100");

        assertThat(list.status()).as(list.toString()).isEqualTo(200);
        JsonNode items = JSON.readTree(list.body()).get("items");
        assertThat(items.size()).as("bugs listed").isPositive();
        assertThat(items.get(0).get("shortDescription").asString()).isNotBlank();
        assertThat(JSON.readTree(web.get(API + "/auth/me").body()).get("username").asString()).isEqualTo("scooby");
    }

    @Test
    @DisplayName("S05 the form's choices are offered: components, owners, priorities, statuses")
    void s05TheFormsChoicesAreOffered() {
        loginAsScooby();

        for (String choices : List.of("/components", "/people", "/priorities", "/statuses")) {
            Page answer = web.get(API + choices);
            assertThat(answer.status()).as(answer.toString()).isEqualTo(200);
            assertThat(JSON.readTree(answer.body()).size()).as(choices).isPositive();
        }
        assertThat(web.get(API + "/priorities").body()).contains("Blocker");
    }

    @Test
    @DisplayName("S06 save with a missing required field names the field and saves nothing")
    void s06MissingRequiredFieldIsNamed() {
        loginAsScooby();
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
        loginAsScooby();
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
        loginAsScooby();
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
        loginAsScooby();

        assertThat(JSON.readTree(web.get(API + "/people").body()).findValuesAsString("username")).as("people").contains("scooby");
        assertThat(JSON.readTree(web.get(API + "/components").body()).size()).as("components").isPositive();
        assertThat(web.get(API + "/people").body()).as("no password leaves the server").doesNotContain("password");
    }

    @Test
    @DisplayName("S10 logout ends the session")
    void s10LogoutEndsSession() {
        loginAsScooby();
        assertThat(web.get(API + "/auth/me").status()).as("logged in").isEqualTo(200);

        Page out = web.json("POST", API + "/auth/logout", "");
        assertThat(out.status()).as(out.toString()).isEqualTo(204);
        assertThat(web.get(API + "/auth/me").status()).as("logged out").isEqualTo(401);
    }

    private Page loginAs(String username, String password) {
        return web.json("POST", API + "/auth/login", JSON.createObjectNode().put("username", username).put("password", password).toString());
    }

    private void loginAsScooby() {
        Page result = loginAs("scooby", "scooby");
        assertThat(result.status()).as("login " + result).isEqualTo(200);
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
