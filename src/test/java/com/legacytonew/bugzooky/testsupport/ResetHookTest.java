package com.legacytonew.bugzooky.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;

/** The reset hook restores the legacy seed data, including ID sequences, and only answers POST. */
class ResetHookTest extends BugzookyWebTest {

    private static final String SEED_BUG_1 = "Another bug!  Oh no!.";
    private static final String BUGS = "/api/v1/bugs";

    @Test
    void resetUndoesAnEditToASeedBug() {
        loginAsScooby();
        int version = Integer.parseInt(web.get(BUGS + "/1").body().replaceFirst("(?s).*\"version\":(\\d+).*", "$1"));
        Page saved = web.json("PUT", BUGS + "/1", """
                {"shortDescription": "Edited by a test", "longDescription": "x", "version": %d}""".formatted(version));
        assertThat(saved.status()).as(saved.toString()).isEqualTo(200);
        assertThat(bugListRows().get(1)).contains("Edited by a test");

        assertThat(web.post(TestResetController.PATH).status()).isEqualTo(204);

        assertThat(bugListRows().get(1)).contains(SEED_BUG_1);
    }

    @Test
    void resetRemovesNewBugsAndRewindsTheIdSequence() {
        loginAsScooby();
        assertThat(addBug("First new bug")).isEqualTo("5");
        assertThat(bugListRows()).hasSize(6);

        web.post(TestResetController.PATH);

        assertThat(bugListRows()).hasSize(5);
        assertThat(addBug("New bug after reset")).as("ids start again from the seed's next id").isEqualTo("5");
    }

    @Test
    void resetKeepsSharedReferencesBetweenBugsAndPeople() {
        loginAsScooby();

        web.post(TestResetController.PATH);

        // Bug 0 is owned by person 3 (daphne). After a reset the owner must still resolve to the
        // same person the people list shows, not a stray copy.
        List<String> bug0 = bugListRows().get(0);
        assertThat(bug0).contains("daphne");
        assertThat(web.get("/api/v1/people").body()).contains("daphne");
    }

    @Test
    void resetOnlyAnswersPost() {
        assertThat(web.get(TestResetController.PATH).status()).isEqualTo(405);
    }

    /** Adds a bug through the API and returns the new bug's id as the list shows it. */
    private String addBug(String shortDescription) {
        Page saved = web.json("POST", BUGS, """
                {"shortDescription": "%s", "longDescription": "Added by ResetHookTest"}""".formatted(shortDescription));
        assertThat(saved.status()).as(saved.toString()).isEqualTo(201);
        return bugListRows().stream()
                .filter(row -> row.contains(shortDescription))
                .map(row -> row.get(0))
                .findFirst()
                .orElseThrow(() -> new AssertionError("New bug not in list: " + shortDescription));
    }
}
