package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W21.S3 (US-41, ADR-023): tidying labels, by anyone signed in, as administering is (BHV-042). {@code PUT
 * /api/v1/labels/{id}} renames a label, and a name another label has, whatever its case, merges the two into
 * that one; {@code DELETE} takes a label off every bug. Each bug it changes records it in its history.
 */
class LabelsTidyApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String BUGS = ApiPaths.BASE + "/bugs";
    private static final String LABELS = ApiPaths.BASE + "/labels";

    private static JsonNode json(Page page) {
        assertThat(page.status()).as(page.body()).isLessThan(300);
        return JSON.readTree(page.body());
    }

    private void label(int bug, String... names) {
        json(web.json("PUT", BUGS + "/" + bug + "/labels", "{\"labels\": " + JSON.writeValueAsString(names) + "}"));
    }

    private int idOf(String name) {
        return json(web.get(LABELS)).valueStream().filter(l -> l.get("name").asString().equals(name)).findFirst()
                .orElseThrow().get("id").asInt();
    }

    private List<String> uses() {
        return json(web.get(LABELS)).valueStream().map(l -> l.get("name").asString() + "=" + l.get("bugs").asInt())
                .toList();
    }

    private List<String> labelsOf(int bug) {
        return json(web.get(BUGS + "/" + bug)).get("labels").valueStream().map(JsonNode::asString).toList();
    }

    private Page rename(int id, String name) {
        return web.json("PUT", LABELS + "/" + id, "{\"name\": " + JSON.writeValueAsString(name) + "}");
    }

    private List<String> lastChanges(int bug) {
        JsonNode history = json(web.get(BUGS + "/" + bug + "/history"));
        JsonNode last = history.get(history.size() - 1);
        return last.get("changes").valueStream().map(f -> f.get("field").asString() + ": "
                + (f.get("from").isNull() ? "none" : f.get("from").asString()) + " -> "
                + (f.get("to").isNull() ? "none" : f.get("to").asString())).toList();
    }

    private static void assertProblem(Page page, int status) {
        assertThat(page.status()).as(page.body()).isEqualTo(status);
        assertThat(page.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
    }

    @Test
    void renamingALabelRenamesItOnEveryBugAndRecordsIt() {
        loginAsScooby();
        label(2, "ui", "Login");
        label(3, "ui");

        JsonNode renamed = json(rename(idOf("ui"), "  Interface "));

        assertThat(renamed.get("name").asString()).isEqualTo("Interface");
        assertThat(renamed.get("bugs").asInt()).isEqualTo(2);
        assertThat(labelsOf(2)).containsExactly("Interface", "Login");
        assertThat(labelsOf(3)).containsExactly("Interface");
        assertThat(uses()).containsExactly("Interface=2", "Login=1");
        assertThat(lastChanges(2)).containsExactly("labels: Login, ui -> Interface, Login");
    }

    @Test
    void renamingToItsOwnNameInAnotherCaseRespellsIt() {
        loginAsScooby();
        label(2, "ui");

        JsonNode renamed = json(rename(idOf("ui"), "UI"));

        assertThat(renamed.get("name").asString()).isEqualTo("UI");
        assertThat(labelsOf(2)).containsExactly("UI");
    }

    @Test
    void renamingToAnotherLabelsNameMergesThemIntoThatOne() {
        loginAsScooby();
        label(2, "ui", "Interface");
        label(3, "ui");
        label(4, "Interface");
        int interfaceId = idOf("Interface");

        JsonNode merged = json(rename(idOf("ui"), "interface"));

        assertThat(merged.get("id").asInt()).isEqualTo(interfaceId);
        assertThat(merged.get("name").asString()).isEqualTo("Interface");
        assertThat(merged.get("bugs").asInt()).isEqualTo(3);
        assertThat(labelsOf(2)).containsExactly("Interface");
        assertThat(labelsOf(3)).containsExactly("Interface");
        assertThat(uses()).containsExactly("Interface=3");
        assertThat(lastChanges(2)).containsExactly("labels: Interface, ui -> Interface");
        assertThat(lastChanges(3)).containsExactly("labels: ui -> Interface");
        assertThat(json(web.get(BUGS + "/4/history")).size()).isEqualTo(1);
    }

    @Test
    void deletingALabelTakesItOffEveryBugAndRecordsIt() {
        loginAsScooby();
        label(2, "ui", "Login");
        label(3, "ui");

        Page deleted = web.json("DELETE", LABELS + "/" + idOf("ui"), "");

        assertThat(deleted.status()).isEqualTo(204);
        assertThat(labelsOf(2)).containsExactly("Login");
        assertThat(labelsOf(3)).isEmpty();
        assertThat(uses()).containsExactly("Login=1");
        assertThat(lastChanges(3)).containsExactly("labels: ui -> none");
    }

    @Test
    void anUnusedLabelIsDeletedWithNothingRecorded() {
        loginAsScooby();
        label(2, "Gone");
        label(2);

        assertThat(web.json("DELETE", LABELS + "/" + idOf("Gone"), "").status()).isEqualTo(204);

        assertThat(uses()).isEmpty();
        assertThat(json(web.get(BUGS + "/2/history")).size()).isEqualTo(2);
    }

    @Test
    void aBadNameOrAnUnknownLabelIsRefused() {
        loginAsScooby();
        label(2, "ui");
        int ui = idOf("ui");

        assertProblem(rename(ui, "  "), 400);
        assertProblem(rename(ui, "a,b"), 400);
        assertProblem(rename(ui, "x".repeat(41)), 400);
        assertProblem(web.json("PUT", LABELS + "/" + ui, "{}"), 400);
        assertProblem(rename(99, "Other"), 404);
        assertProblem(web.json("DELETE", LABELS + "/99", ""), 404);
        assertThat(uses()).containsExactly("ui=1");
    }

    @Test
    void someoneNotSignedInMayNotTidyLabels() {
        loginAsScooby();
        label(2, "ui");
        int ui = idOf("ui");
        web.json("POST", ApiPaths.BASE + "/auth/logout", "");

        assertProblem(rename(ui, "Other"), 401);
        assertProblem(web.json("DELETE", LABELS + "/" + ui, ""), 401);
    }
}
