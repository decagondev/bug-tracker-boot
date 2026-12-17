package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W21.S1 (US-41, ADR-023): labels are free text anyone adds, one list of names whatever their case.
 * {@code PUT /api/v1/bugs/{id}/labels} sets a bug's labels; bugs and the list show them; {@code GET
 * /api/v1/labels} lists every name and how many bugs have it; the list filters by them; the history records
 * each change, and the bug's version stays as it was.
 */
class LabelsApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String BUGS = ApiPaths.BASE + "/bugs";
    private static final String LABELS = ApiPaths.BASE + "/labels";

    private static JsonNode json(Page page) {
        assertThat(page.status()).as(page.body()).isLessThan(300);
        return JSON.readTree(page.body());
    }

    private static List<String> texts(JsonNode array) {
        return array.valueStream().map(JsonNode::asString).toList();
    }

    private Page label(int bug, String... names) {
        return web.json("PUT", BUGS + "/" + bug + "/labels", "{\"labels\": " + JSON.writeValueAsString(names) + "}");
    }

    private List<Integer> ids(String query) {
        return json(web.get(BUGS + "?" + query)).get("items").valueStream().map(b -> b.get("id").asInt()).toList();
    }

    private static void assertProblem(Page page, int status) {
        assertThat(page.status()).as(page.body()).isEqualTo(status);
        assertThat(page.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
    }

    @Test
    void aBugHasNoLabelsAtFirstAndThereAreNone() {
        loginAsScooby();

        assertThat(texts(json(web.get(BUGS + "/2")).get("labels"))).isEmpty();
        assertThat(texts(json(web.get(BUGS)).get("items").get(0).get("labels"))).isEmpty();
        assertThat(json(web.get(LABELS)).size()).isZero();
    }

    @Test
    void labelsAreSetTrimmedSortedAndShownOnTheBugAndTheList() {
        loginAsScooby();

        Page set = label(2, "ui", "  Login ");

        assertThat(texts(json(set))).containsExactly("Login", "ui");
        assertThat(texts(json(web.get(BUGS + "/2")).get("labels"))).containsExactly("Login", "ui");
        assertThat(texts(json(web.get(BUGS)).get("items").get(2).get("labels"))).containsExactly("Login", "ui");
        JsonNode listed = json(web.get(LABELS));
        assertThat(listed.valueStream().map(l -> l.get("name").asString() + "=" + l.get("bugs").asInt()))
                .containsExactly("Login=1", "ui=1");
    }

    @Test
    void aNameIsOneLabelWhateverItsCaseAndKeepsItsFirstSpelling() {
        loginAsScooby();
        label(2, "ui");

        assertThat(texts(json(label(3, "UI", "Crash", "crash ")))).containsExactly("Crash", "ui");

        assertThat(json(web.get(LABELS)).valueStream().map(l -> l.get("name").asString() + "=" + l.get("bugs").asInt()))
                .containsExactly("Crash=1", "ui=2");
    }

    @Test
    void settingThemAgainReplacesThemAndAnUnusedLabelStaysListed() {
        loginAsScooby();
        label(2, "ui", "Login");

        assertThat(texts(json(label(2, "Login")))).containsExactly("Login");
        assertThat(texts(json(label(2)))).isEmpty();

        assertThat(json(web.get(LABELS)).valueStream().map(l -> l.get("name").asString() + "=" + l.get("bugs").asInt()))
                .containsExactly("Login=0", "ui=0");
    }

    @Test
    void theListAndTheExportFilterByAnyOfTheLabelsNamedCaseIgnored() {
        loginAsScooby();
        label(1, "ui");
        label(3, "Login");
        label(4, "ui", "Login");

        assertThat(ids("label=UI")).containsExactly(1, 4);
        assertThat(ids("label=ui&label=login")).containsExactly(1, 3, 4);
        assertThat(ids("label=ui&status=New")).containsExactly(4);
        assertThat(ids("label=nobody")).isEmpty();
        String csv = web.get(BUGS + "/export?label=login").body();
        assertThat(csv.lines().skip(1).map(l -> l.substring(0, l.indexOf(',')))).containsExactly("3", "4");
    }

    @Test
    void eachChangeIsInTheHistoryAndTheVersionStaysAsItWas() {
        loginAsScooby();
        JsonNode before = json(web.get(BUGS + "/2"));

        label(2, "ui", "Login");
        label(2, "Login");
        label(2, "Login");

        JsonNode after = json(web.get(BUGS + "/2"));
        assertThat(after.get("version").asInt()).isEqualTo(before.get("version").asInt());
        assertThat(after.get("updatedDate")).isEqualTo(before.get("updatedDate"));
        JsonNode history = json(web.get(BUGS + "/2/history"));
        assertThat(history.valueStream().map(c -> c.get("changes").get(0))
                .map(f -> f.get("field").asString() + ": " + (f.get("from").isNull() ? "none" : f.get("from").asString())
                        + " -> " + f.get("to").asString()))
                .containsExactly("labels: none -> Login, ui", "labels: Login, ui -> Login");
        assertThat(history.get(0).get("author").get("username").asString()).isEqualTo("scooby");
    }

    @Test
    void aBlankOrLongNameTooManyOrAnUnknownBugIsRefused() {
        loginAsScooby();

        assertProblem(label(2, "ok", "  "), 400);
        assertProblem(label(2, "x".repeat(41)), 400);
        // A comma would split it in the list's filter and in the history, so a name has none.
        assertProblem(label(2, "a,b"), 400);
        assertProblem(label(2, java.util.stream.IntStream.range(0, 21).mapToObj(i -> "l" + i).toArray(String[]::new)), 400);
        assertProblem(web.json("PUT", BUGS + "/2/labels", "{}"), 400);
        assertProblem(label(99, "ui"), 404);
        assertThat(texts(json(label(2, "x".repeat(40))))).hasSize(1);
        assertThat(texts(json(label(2, java.util.stream.IntStream.range(0, 20).mapToObj(i -> "l" + i)
                .toArray(String[]::new))))).hasSize(20);
    }
}
