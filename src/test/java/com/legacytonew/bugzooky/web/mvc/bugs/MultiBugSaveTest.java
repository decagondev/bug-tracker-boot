package com.legacytonew.bugzooky.web.mvc.bugs;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Date;
import java.util.List;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The bulk save on Spring MVC (W3.S8), each expectation taken from the Stripes save it replaces (probed with
 * browser-shaped posts on the W3.S7 build and {@code baseline/wave-0}), apart from the deviations named.
 */
class MultiBugSaveTest extends BugzookyWebTest {

    private static final String BULK = MultiBugController.PATH;
    private static final String LONG = "A long description of 25+ characters";

    @Autowired
    BugService bugs;

    @BeforeEach
    void login() {
        loginAs("scooby", "scooby");
    }

    private StripesForm bulkAdd() {
        return web.get(BULK).formFor("MultiBug.action");
    }

    private StripesForm bulkEdit(int... ids) {
        StripesForm list = web.get(BugListController.PATH).formFor("MultiBug.action");
        for (int id : ids) {
            list.add("bugs", String.valueOf(id));
        }
        return list.submit("view").formFor("MultiBug.action");
    }

    /** Fills a row with values that pass, then the given short description. */
    private static StripesForm row(StripesForm form, int row, String shortDescription) {
        String p = "bugs[" + row + "].";
        return form.set(p + "component", "1").set(p + "owner", "2").set(p + "priority", "Low")
                .set(p + "shortDescription", shortDescription).set(p + "longDescription", LONG);
    }

    private static String errors(Page page) {
        return String.join(" / ", page.doc().select("#pageContent ol > li").eachText());
    }

    private static String chosen(Document doc, String select) {
        Element option = doc.selectFirst("select[name=" + select + "] option[selected]");
        return option == null ? null : option.val();
    }

    private static String textarea(Document doc, String name) {
        return doc.selectFirst("textarea[name=" + name + "]").wholeText();
    }

    private int lastId() {
        return bugs.findAll().stream().mapToInt(Bug::getId).max().orElseThrow();
    }

    @Test
    void aGoodSaveGoesToTheList() {
        Page saved = row(bulkAdd(), 0, "Bulk one").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(saved.location()).hasValue(web.resolve(BugListController.PATH).toString());
    }

    @Test
    void bulkAddedBugsGetTheNextIdsButNoOpenDateAndNoStatus() {
        int before = lastId();

        row(row(bulkAdd(), 0, "First added"), 1, "Second added").submit("save");

        Bug first = bugs.find(before + 1).orElseThrow();
        Bug second = bugs.find(before + 2).orElseThrow();
        assertThat(first.getShortDescription()).isEqualTo("First added");
        assertThat(second.getShortDescription()).isEqualTo("Second added");
        assertThat(first.getOpenDate()).isNull();
        assertThat(first.getStatus()).isNull();
        assertThat(first.getComponent().getId()).isEqualTo(1);
        assertThat(first.getOwner().getUsername()).isEqualTo("scrappy");
        assertThat(first.getPriority()).isEqualTo(Priority.Low);
        assertThat(first.getLongDescription()).isEqualTo(LONG);
    }

    @Test
    void bulkEditChangesOnlyThePagesFields() {
        Bug bug = bugs.find(3).orElseThrow();
        bug.setPercentComplete(0.4f);
        bug.setDueDate(new Date(0));
        Attachment file = new Attachment();
        file.setName("a.txt");
        file.setData(new byte[] {1});
        file.setSize(1);
        bugs.save(bug, file);
        Date opened = bug.getOpenDate();

        Page saved = bulkEdit(3).set("bugs[0].priority", "Trivial").set("bugs[0].owner", "5").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        Bug after = bugs.find(3).orElseThrow();
        assertThat(after.getPriority()).isEqualTo(Priority.Trivial);
        assertThat(after.getOwner().getUsername()).isEqualTo("fred");
        assertThat(after.getStatus()).isEqualTo(Status.New);
        assertThat(after.getPercentComplete()).isEqualTo(0.4f);
        assertThat(after.getDueDate()).isEqualTo(new Date(0));
        assertThat(after.getOpenDate()).isEqualTo(opened);
        assertThat(after.getAttachments()).hasSize(1);
    }

    @Test
    void valuesAreTrimmedAndTheFirstOfTwoCounts() {
        StripesForm form = bulkAdd().set("bugs[0].component", " 1 ").set("bugs[0].owner", "02").set("bugs[0].priority", " Low ")
                .set("bugs[0].shortDescription", "  first  ").add("bugs[0].shortDescription", "second")
                .set("bugs[0].longDescription", "  " + LONG + "  ");

        form.submit("save");

        Bug added = bugs.find(lastId()).orElseThrow();
        assertThat(added.getShortDescription()).isEqualTo("first");
        assertThat(added.getLongDescription()).isEqualTo(LONG);
        assertThat(added.getOwner().getId()).isEqualTo(2);
    }

    @Test
    void textOutsideAsciiIsSavedAsTyped() {
        row(bulkAdd(), 0, "Ünïcødé ✓ 日本").submit("save");

        assertThat(bugs.find(lastId()).orElseThrow().getShortDescription()).isEqualTo("Ünïcødé ✓ 日本");
    }

    @Test
    void anIdThatFindsNoBugAddsOne() {
        int before = lastId();

        row(bulkAdd().set("bugs[0]", "999"), 0, "Unknown id").submit("save");

        assertThat(bugs.find(999)).isEmpty();
        assertThat(bugs.find(before + 1).orElseThrow().getShortDescription()).isEqualTo("Unknown id");
    }

    @Test
    void anOwnerThatFindsNobodyIsSavedAsNone() {
        // As on the single form (BHV-052): "required" was checked on what was typed.
        row(bulkAdd(), 0, "Nobody's").set("bugs[0].owner", "999").submit("save");

        assertThat(bugs.find(lastId()).orElseThrow().getOwner()).isNull();
    }

    @Test
    void aBlankFormSavesNothing() {
        int before = bugs.findAll().size();

        Page saved = bulkAdd().set("bugs[3].shortDescription", "   ").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(bugs.findAll()).hasSize(before);
    }

    @Test
    void aBlankRowAboveARowWithErrorsShowsTheErrors() {
        // Passed on the original too: a browser sends every field, so the row was checked before the save failed.
        Page back = bulkAdd().set("bugs[1].shortDescription", "Second row, nothing else").submit("save");

        assertThat(back.status()).isEqualTo(200);
        assertThat(errors(back)).isEqualTo("Component is a required field / Long Description is a required field"
                + " / Assigned To is a required field / Priority is a required field");
    }

    @Test
    void anEditedRowEmptiedOfEverythingIsNotBlankItHasItsId() {
        Page back = bulkEdit(2).set("bugs[0].component", "").set("bugs[0].owner", "").set("bugs[0].priority", "")
                .set("bugs[0].shortDescription", "").set("bugs[0].longDescription", "").submit("save");

        assertThat(errors(back)).isEqualTo("Component is a required field / Long Description is a required field"
                + " / Assigned To is a required field / Priority is a required field / Short Description is a required field");
    }

    @Test
    void theLengthsAreCountedAfterTrimming() {
        Page ok = bulkAdd().set("bugs[0].component", "1").set("bugs[0].owner", "1").set("bugs[0].priority", "Low")
                .set("bugs[0].shortDescription", "  " + "y".repeat(75) + "  ").set("bugs[0].longDescription", " " + "z".repeat(25) + " ")
                .submit("save");
        assertThat(ok.status()).as(errors(ok)).isEqualTo(302);

        Page refused = bulkAdd().set("bugs[0].component", "1").set("bugs[0].owner", "1").set("bugs[0].priority", "Low")
                .set("bugs[0].shortDescription", "y".repeat(76)).set("bugs[0].longDescription", " " + "z".repeat(24) + " ")
                .submit("save");
        assertThat(errors(refused)).isEqualTo("Long Description must be at least 25 characters long"
                + " / Short Description must be no more than 75 characters long");
    }

    @Test
    void valuesThatDontConvertAreNamed() {
        Page back = row(bulkAdd(), 0, "Bad values").set("bugs[0]", "zz").set("bugs[0].component", "abc")
                .set("bugs[0].owner", "9x").set("bugs[0].priority", "Huge").submit("save");

        assertThat(errors(back)).isEqualTo("The number zz is not a valid Bug ID / The number abc is not a valid Component ID"
                + " / The number 9x is not a valid Person ID / The value \"Huge\" is not a valid value for field Priority");
    }

    @Test
    void theSameMessageForTheSameValueIsListedOnce() {
        StripesForm form = bulkAdd();
        for (int row = 0; row < 3; row++) {
            form.set("bugs[" + row + "].shortDescription", row == 1 ? "w".repeat(80) : "y".repeat(76));
        }

        Page back = form.submit("save");

        assertThat(errors(back)).as("required once each; two different over-long values, so twice").isEqualTo(
                "Component is a required field / Long Description is a required field / Assigned To is a required field"
                        + " / Priority is a required field / Short Description must be no more than 75 characters long"
                        + " / Short Description must be no more than 75 characters long");
        assertThat(back.doc().select("textarea.error[name$=shortDescription]")).hasSize(3);
    }

    @Test
    void aBadIdIsPrintedAsText() {
        // DEV-016: the original named the field instead ("The number Bugs is not a valid Bug ID", BUG-027).
        Page back = row(bulkAdd(), 0, "a").set("bugs[0]", "<b>x").submit("save");

        assertThat(errors(back)).isEqualTo("The number <b>x is not a valid Bug ID");
        assertThat(back.doc().select("#pageContent ol b")).isEmpty();
        assertThat(back.doc().selectFirst("input[name=bugs[0]]").val()).isEqualTo("<b>x");
    }

    @Test
    void theSameBadIdInTwoRowsIsOneError() {
        Page back = row(row(bulkAdd(), 0, "a").set("bugs[0]", "zz"), 1, "b").set("bugs[1]", "zz").submit("save");

        assertThat(errors(back)).isEqualTo("The number zz is not a valid Bug ID");
    }

    @Test
    void withinAColumnRequiredComesFirstThenTheRowsInOrder() {
        // DEV-026: the original's order here followed hash codes; "required" now comes first even from a later row.
        Page back = row(row(bulkAdd(), 0, "a"), 1, "b").set("bugs[0].longDescription", "too short").set("bugs[1].longDescription", "")
                .submit("save");

        assertThat(errors(back)).isEqualTo("Long Description is a required field / Long Description must be at least 25 characters long");
    }

    @Test
    void aFailedSaveShowsTheRowsThatWerentBlankNumberedAgain() {
        Page back = row(bulkAdd(), 3, "  <b>kept</b>  ").set("bugs[3].longDescription", "short").submit("save");

        Document doc = back.doc();
        assertThat(doc.select("input[type=hidden][name^=bugs]").eachAttr("name")).containsExactly("bugs[0]");
        assertThat(chosen(doc, "bugs[0].component")).isEqualTo("1");
        assertThat(chosen(doc, "bugs[0].priority")).isEqualTo("Low");
        assertThat(textarea(doc, "bugs[0].shortDescription")).as("no error: trimmed, and as text").isEqualTo("\n<b>kept</b>");
        assertThat(textarea(doc, "bugs[0].longDescription")).as("an error: as typed").isEqualTo("\nshort");
        assertThat(doc.select("textarea b")).isEmpty();
    }

    @Test
    void aFieldWithAnErrorShowsWhatWasTypedAndIsFlagged() {
        Page back = row(bulkAdd(), 0, "ok").set("bugs[0].owner", "9x").set("bugs[0].component", "")
                .set("bugs[0].longDescription", "  tiny  ").submit("save");

        Document doc = back.doc();
        assertThat(chosen(doc, "bugs[0].owner")).as("9x matches no option").isNull();
        assertThat(chosen(doc, "bugs[0].component")).as("left blank: Select One").isEqualTo("");
        assertThat(textarea(doc, "bugs[0].longDescription")).isEqualTo("\n  tiny  ");
        assertThat(doc.select(".error").eachAttr("name"))
                .containsExactly("bugs[0].component", "bugs[0].owner", "bugs[0].longDescription");
    }

    @Test
    void theCursorStartsInTheFirstFieldWithAnErrorInPageOrder() {
        Page back = row(row(bulkAdd(), 0, "a"), 1, "b").set("bugs[0].longDescription", "short").set("bugs[1].component", "")
                .submit("save");

        Element focused = back.doc().selectFirst("[id^=stripes-]");
        assertThat(focused.attr("name")).isEqualTo("bugs[0].longDescription");
        assertThat(back.doc().select("[id^=stripes-]")).hasSize(1);
        Element script = focused.nextElementSibling();
        assertThat(script.tagName()).isEqualTo("script");
        assertThat(script.data()).isEqualTo("setTimeout(function(){try{var z=document.getElementById('" + focused.id()
                + "');z.focus();}catch(e){}},1);");
    }

    @Test
    void aBadIdIsFlaggedOnItsHiddenFieldAndGetsTheCursor() {
        Page back = row(bulkAdd(), 0, "a").set("bugs[0]", "zz").submit("save");

        Element hidden = back.doc().selectFirst("input[name=bugs[0]]");
        assertThat(hidden.val()).isEqualTo("zz");
        assertThat(hidden.hasClass("error")).isTrue();
        assertThat(hidden.id()).startsWith("stripes-");
        assertThat(back.doc().selectFirst("table.display tr:has(td) > td").text()).as("no bug, no id shown").isEmpty();
    }

    @Test
    void anUnknownIdIsShownBlankAfterAFailedSave() {
        Page back = row(bulkAdd(), 0, "a").set("bugs[0]", "999").set("bugs[0].priority", "").submit("save");

        assertThat(back.doc().selectFirst("input[name=bugs[0]]").val()).isEqualTo("");
    }

    @Test
    void theEventCanBeNamedOrAnImageButton() {
        int before = bugs.findAll().size();

        row(bulkAdd(), 0, "Named").remove("save").add("_eventName", "save").submitWithoutButton();
        row(bulkAdd(), 0, "Image").remove("save").add("save.x", "3").add("save.y", "4").submitWithoutButton();

        assertThat(bugs.findAll()).hasSize(before + 2);
    }

    @Test
    void aPostNoPageCouldSendIsRefusedAndChangesNothing() {
        int before = bugs.findAll().size();

        Page noSourcePage = row(bulkAdd(), 0, "x").remove("_sourcePage").submit("save");
        Page forged = row(bulkAdd(), 0, "x").set("_sourcePage", "/bugzooky/MultiBug.action").submit("save");
        Page unknownEvent = row(bulkAdd(), 0, "x").add("_eventName", "delete").submit("save");

        assertThat(List.of(noSourcePage.status(), forged.status(), unknownEvent.status())).containsOnly(400);
        assertThat(noSourcePage.body()).contains("was not sent from a Bugzooky page");
        assertThat(bugs.findAll()).hasSize(before);
    }
}
