package com.legacytonew.bugzooky.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;

/** The reset hook restores the legacy seed data, including ID sequences, and only answers POST. */
class ResetHookTest extends BugzookyWebTest {

    private static final String SEED_BUG_1 = "Another bug! Oh no!.";

    @Test
    void resetUndoesAnEditToASeedBug() {
        loginAsScooby();
        Page saved = web.get("/bugzooky/SingleBug.action?bug=1").formFor("SingleBug.action")
                .set("bug.shortDescription", "Edited by a test")
                .submit("save");
        assertThat(saved.status()).as(saved.toString()).isEqualTo(302);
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
        // same person the people admin page shows, not a stray copy.
        List<String> bug0 = bugListRows().get(0);
        assertThat(bug0).contains("daphne");
        assertThat(web.get("/bugzooky/AdministerPeople.action").body()).contains("daphne");
    }

    @Test
    void resetOnlyAnswersPost() {
        assertThat(web.get(TestResetController.PATH).status()).isEqualTo(405);
    }

    /** Adds a bug through the real form and returns the new bug's id as shown in the list. */
    private String addBug(String shortDescription) {
        Page saved = web.get("/bugzooky/SingleBug.action").formFor("SingleBug.action")
                .set("bug.shortDescription", shortDescription)
                .set("bug.longDescription", "Added by ResetHookTest")
                .submit("save");
        assertThat(saved.status()).as(saved.toString()).isEqualTo(302);
        return bugListRows().stream()
                .filter(row -> row.contains(shortDescription))
                .map(row -> row.get(0))
                .findFirst()
                .orElseThrow(() -> new AssertionError("New bug not in list: " + shortDescription));
    }
}
