package com.legacytonew.bugzooky.web.mvc.bugs;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The bug form's save on Spring MVC (W3.S6), each expectation taken from the Stripes save it replaces
 * (probed on the W3.S5 build, whose save was still the legacy one).
 */
class SingleBugSaveTest extends BugzookyWebTest {

    private static final String FORM = SingleBugController.PATH;

    @Autowired
    BugService bugs;

    @BeforeEach
    void login() {
        loginAs("scooby", "scooby");
    }

    private StripesForm form(String query) {
        // "?bug=<id>" opens that bug's page, /bugs/<id>, since W4.S6 (DEV-011); "" the add form.
        return web.get(query.startsWith("?bug=") ? "/bugs/" + query.substring(5) : SingleBugController.NEW + query)
                .formFor("SingleBug.action");
    }

    private StripesForm newBug() {
        return form("").set("bug.shortDescription", "A new one").set("bug.longDescription", "Found today");
    }

    private static String errors(Page page) {
        return String.join(" / ", page.doc().select("#pageContent > ol > li").eachText());
    }

    private int lastId() {
        return bugs.findAll().stream().mapToInt(Bug::getId).max().orElseThrow();
    }

    @Test
    void saveAndReturnGoesToTheBugList() {
        Page saved = form("?bug=2").set("bug.priority", "Low").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(saved.location()).hasValue(web.resolve("/bugs").toString());
        assertThat(bugs.find(2).orElseThrow().getPriority()).isEqualTo(Priority.Low);
    }

    @Test
    void aNewBugGetsTheNextIdAndTodaysDate() {
        int last = lastId();

        newBug().submit("save");

        Bug added = bugs.find(last + 1).orElseThrow();
        assertThat(added.getShortDescription()).isEqualTo("A new one");
        assertThat(added.getStatus()).isEqualTo(Status.New);
        assertThat(added.getPriority()).isEqualTo(Priority.Medium);
        assertThat(added.getOpenDate()).isNotNull();
    }

    @Test
    void saveAndAddAnotherReopensTheSavedBug() {
        // BHV-027: the same bug, not a blank form.
        assertThat(form("?bug=2").submit("saveAndAgain").location())
                .hasValue(web.resolve("/bugs/2").toString());
        assertThat(newBug().submit("saveAndAgain").location())
                .hasValue(web.resolve("/bugs/" + lastId()).toString());
    }

    @Test
    void theEventCanBeNamedAsStripesAllowed() {
        assertThat(form("?bug=2").set("bug.priority", "Critical").add("_eventName", "saveAndAgain").submitWithoutButton()
                .location()).hasValue(web.resolve("/bugs/2").toString());
        assertThat(bugs.find(2).orElseThrow().getPriority()).isEqualTo(Priority.Critical);

        assertThat(form("?bug=2").set("bug.priority", "Low").add("save.x", "4").submitWithoutButton().status())
                .as("an image button").isEqualTo(302);
        assertThat(bugs.find(2).orElseThrow().getPriority()).isEqualTo(Priority.Low);
    }

    @Test
    void anEventTheFormDoesNotHaveIsABadRequest() {
        Page page = form("?bug=2").add("_eventName", "delete").submitWithoutButton();

        assertThat(page.status()).isEqualTo(400);
        assertThat(page.doc().select("p.message").text()).isEqualTo(
                "This form was not sent from a Bugzooky page, so it can't be processed.");
    }

    @Test
    void textIsTrimmedAndAFieldsFirstValueCounts() {
        form("?bug=2").set("bug.shortDescription", "  padded  ").add("bug.shortDescription", "second")
                .set("bug.longDescription", "\n  long  \n").set("bug.priority", " High ").submit("save");

        Bug bug = bugs.find(2).orElseThrow();
        assertThat(bug.getShortDescription()).isEqualTo("padded");
        assertThat(bug.getLongDescription()).isEqualTo("long");
        assertThat(bug.getPriority()).isEqualTo(Priority.High);
    }

    @Test
    void aFieldThePostLeavesOutKeepsItsValueAndABlankOneClearsIt() {
        form("?bug=2").set("bug.dueDate", "31/12/2030").set("bug.percentComplete", "40").submit("save");

        form("?bug=2").remove("bug.dueDate").set("bug.percentComplete", "  ").submit("save");

        Bug bug = bugs.find(2).orElseThrow();
        assertThat(bug.getDueDate()).isEqualTo(new GregorianCalendar(2030, Calendar.DECEMBER, 31).getTime());
        assertThat(bug.getPercentComplete()).isNull();
    }

    @Test
    void datesAndPercentagesReadAsTheLegacyFormReadThem() {
        form("?bug=2").set("bug.dueDate", "1/2").set("bug.percentComplete", "50").submit("save");

        Bug bug = bugs.find(2).orElseThrow();
        assertThat(bug.getDueDate()).as("the year is added").isEqualTo(
                new GregorianCalendar(Calendar.getInstance(Locale.getDefault()).get(Calendar.YEAR), Calendar.FEBRUARY, 1).getTime());
        assertThat(bug.getPercentComplete()).isEqualTo(0.5f);
    }

    @Test
    void anIdThatIsNotANumberIsAnErrorAndSavesNothing() {
        // DEV-016: the original named the field instead ("The number Bug is not a valid Bug ID", BUG-027).
        int before = bugs.findAll().size();

        Page back = form("?bug=2").set("bug", "<i>2").set("bug.shortDescription", "From a bad id").submit("save");

        assertThat(back.status()).isEqualTo(200);
        assertThat(errors(back)).isEqualTo("The number <i>2 is not a valid Bug ID");
        assertThat(back.doc().select("#pageContent ol i")).isEmpty();
        assertThat(bugs.findAll()).hasSize(before);
        assertThat(bugs.find(2).orElseThrow().getShortDescription()).isNotEqualTo("From a bad id");
    }

    @Test
    void anUnknownOrBlankIdSavesANewBug() {
        int last = lastId();

        form("?bug=2").set("bug", "999").set("bug.shortDescription", "From a stale page").submit("save");
        form("?bug=2").set("bug", "").set("bug.shortDescription", "From a blank id").submit("save");

        assertThat(bugs.find(999)).isEmpty();
        assertThat(bugs.find(last + 1).orElseThrow().getShortDescription()).isEqualTo("From a stale page");
        assertThat(bugs.find(last + 2).orElseThrow().getShortDescription()).isEqualTo("From a blank id");
        assertThat(bugs.find(2).orElseThrow().getShortDescription()).isNotIn("From a stale page", "From a blank id");
    }

    @Test
    void conversionErrorsUseStripesMessagesWithTheTypedValueEscaped() {
        Page back = form("?bug=2").set("bug.priority", "low").set("bug.status", "Done").set("bug.dueDate", "  <b>soon</b>  ")
                .set("bug.percentComplete", "  -5%  ").submit("save");

        assertThat(errors(back)).isEqualTo("The value (<b>soon</b>) entered in field Due Date must be a valid date"
                + " / Percent Complete must be a number between 0 and 100"
                + " / The value \"low\" is not a valid value for field Priority"
                + " / The value \"Done\" is not a valid value for field Status");
        assertThat(back.doc().select("#pageContent ol b")).isEmpty();
    }

    @Test
    void aPercentageThatIsNotANumberIsNotAlsoOutOfRange() {
        Page back = form("?bug=2").set("bug.percentComplete", "abc").submit("save");

        assertThat(errors(back)).isEqualTo("The value (abc) entered in field Percent Complete must be a valid number");
    }

    @Test
    void aStoredPercentageOutOfRangeIsCheckedOnlyWhenItIsTyped() {
        // The original's own BUG-023 could store 150%; Stripes checks the range of a converted, posted value.
        bugs.find(2).orElseThrow().setPercentComplete(1.5f);

        assertThat(form("?bug=2").remove("bug.percentComplete").submit("save").status()).isEqualTo(302);
        bugs.find(2).orElseThrow().setPercentComplete(1.5f);
        Page back = form("?bug=2").set("bug.percentComplete", "abc").submit("save");

        assertThat(errors(back)).isEqualTo("The value (abc) entered in field Percent Complete must be a valid number");
    }

    @Test
    void anAttachmentIsStoredWithTheBug() {
        byte[] content = "line one\nline two".getBytes(StandardCharsets.UTF_8);

        form("?bug=2").file("newAttachment", "notes.txt", "text/plain", content).submit("save");

        Attachment stored = bugs.find(2).orElseThrow().getAttachments().get(0);
        assertThat(stored.getName()).isEqualTo("notes.txt");
        assertThat(stored.getContentType()).isEqualTo("text/plain");
        assertThat(stored.getSize()).isEqualTo(content.length);
        assertThat(stored.getData()).isEqualTo(content);
    }

    @Test
    void noFileChosenAddsNoAttachment() {
        int before = bugs.find(2).orElseThrow().getAttachments().size();

        form("?bug=2").file("newAttachment", "", "application/octet-stream", new byte[0]).submit("save");

        assertThat(bugs.find(2).orElseThrow().getAttachments()).hasSize(before);
    }

    @Test
    void aRejectedSaveKeepsNoAttachment() {
        int before = bugs.find(2).orElseThrow().getAttachments().size();

        Page back = form("?bug=2").set("bug.shortDescription", "").file("newAttachment", "a.txt", "text/plain", new byte[] {65})
                .submit("save");

        assertThat(back.status()).isEqualTo(200);
        assertThat(bugs.find(2).orElseThrow().getAttachments()).hasSize(before);
    }

    @Test
    void aFailedSaveOfABugWithAttachmentsStillListsThem() {
        form("?bug=2").file("newAttachment", "kept.txt", "text/plain", "kept".getBytes(StandardCharsets.UTF_8)).submit("save");

        Page back = form("?bug=2").set("bug.shortDescription", "").submit("save");

        assertThat(back.doc().select("#pageContent form").text()).contains("kept.txt (4 bytes) - kept...");
        assertThat(back.doc().select("a[href*=/attachment/2/]").eachText()).contains("kept...");
        assertThat(back.doc().selectFirst("input[name=bug]").val()).isEqualTo("2");
    }
}
