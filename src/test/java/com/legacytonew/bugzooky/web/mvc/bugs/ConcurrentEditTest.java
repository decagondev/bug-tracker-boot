package com.legacytonew.bugzooky.web.mvc.bugs;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * DEV-036 (W5.S5): a save made from a form opened before someone else saved the same bug is refused, and the
 * form comes back with what was typed and a message; saving it again replaces the other edit knowingly.
 * The original kept whichever save came last.
 */
class ConcurrentEditTest extends BugzookyWebTest {

    private static final String BULK = MultiBugController.PATH;

    @Autowired
    BugService bugs;

    @Test
    void theEditFormCarriesTheBugsVersionAndTheAddFormNone() {
        loginAsScooby();

        assertThat(web.get("/bugs/2").doc().select("input[name=bug.version]").attr("value"))
                .isEqualTo(String.valueOf(bugs.find(2).orElseThrow().getVersion()));
        assertThat(web.get("/bugs/new").doc().select("input[name=bug.version]")).isEmpty();
    }

    @Test
    void aSaveFromAFormOpenedBeforeAnotherSaveIsRefused() {
        loginAsScooby();
        StripesForm first = web.get("/bugs/2").formFor("SingleBug.action");
        StripesForm second = web.get("/bugs/2").formFor("SingleBug.action");
        assertThat(first.set("bug.shortDescription", "First edit").submit("save").status()).isEqualTo(302);

        Page refused = second.set("bug.shortDescription", "Second edit").submit("save");

        assertThat(refused.status()).isEqualTo(200);
        assertThat(refused.body()).contains(SingleBugController.CONFLICT);
        assertThat(refused.doc().select("input[name=bug.shortDescription]").attr("value")).isEqualTo("Second edit");
        assertThat(bugs.find(2).orElseThrow().getShortDescription()).isEqualTo("First edit");

        Page again = refused.formFor("SingleBug.action").submit("save");

        assertThat(again.status()).as("the form came back with the current version").isEqualTo(302);
        assertThat(bugs.find(2).orElseThrow().getShortDescription()).isEqualTo("Second edit");
    }

    @Test
    void aFormWithErrorsKeepsTheVersionItWasOpenedWith() {
        loginAsScooby();
        StripesForm stale = web.get("/bugs/2").formFor("SingleBug.action");
        assertThat(web.get("/bugs/2").formFor("SingleBug.action").set("bug.shortDescription", "Meanwhile")
                .submit("save").status()).isEqualTo(302);

        Page withErrors = stale.set("bug.longDescription", "").submit("save");
        Page fixed = withErrors.formFor("SingleBug.action").set("bug.longDescription", "Long enough now").submit("save");

        assertThat(fixed.body()).as("fixing the error doesn't hide the other save").contains(SingleBugController.CONFLICT);
        assertThat(bugs.find(2).orElseThrow().getShortDescription()).isEqualTo("Meanwhile");
    }

    @Test
    void aPostWithNoVersionIsSavedAsTheOriginalDid() {
        loginAsScooby();

        Page saved = web.get("/bugs/2").formFor("SingleBug.action").remove("bug.version")
                .set("bug.shortDescription", "No version").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(bugs.find(2).orElseThrow().getShortDescription()).isEqualTo("No version");
    }

    @Test
    void aBulkSaveWithAnyRowOpenedBeforeAnotherSaveSavesNothing() {
        loginAsScooby();
        StripesForm bulk = web.get(BULK + "?bugs=1&bugs=3").formFor("MultiBug.action");
        assertThat(web.get("/bugs/3").formFor("SingleBug.action").set("bug.shortDescription", "Meanwhile")
                .submit("save").status()).isEqualTo(302);

        Page refused = bulk.set("bugs[0].shortDescription", "Bulk one").set("bugs[1].shortDescription", "Bulk three")
                .submit("save");

        assertThat(refused.status()).isEqualTo(200);
        assertThat(refused.body()).contains(MultiBugController.conflict(3));
        assertThat(bugs.find(1).orElseThrow().getShortDescription()).as("nothing saved").isNotEqualTo("Bulk one");
        assertThat(bugs.find(3).orElseThrow().getShortDescription()).isEqualTo("Meanwhile");

        Page again = refused.formFor("MultiBug.action").submit("save");

        assertThat(again.status()).isEqualTo(302);
        assertThat(bugs.find(1).orElseThrow().getShortDescription()).isEqualTo("Bulk one");
        assertThat(bugs.find(3).orElseThrow().getShortDescription()).isEqualTo("Bulk three");
    }
}
