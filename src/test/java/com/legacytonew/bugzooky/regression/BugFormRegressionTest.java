package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The single bug form's legacy defects, fixed when it moved to Spring MVC (W3.S5). Each test failed on
 * the JSP form first.
 */
class BugFormRegressionTest extends BugzookyWebTest {

    private static final String FORM = "/bugzooky/SingleBug.action";

    @Autowired
    BugService bugs;

    @BeforeEach
    void login() {
        loginAs("scooby", "scooby");
    }

    private static String errors(Page page) {
        return String.join(" / ", page.doc().select("#pageContent ol > li").eachText());
    }

    @Test
    void BUG022_theAddFormSelectsStatusNew() {
        // DEV-014: the JSP asked for New, but no status was checked.
        Document form = web.get(FORM).doc();

        assertThat(form.select("input[name=bug.status][checked]").eachAttr("value")).containsExactly("New");
    }

    @Test
    void BUG022_aBugSavedFromTheAddFormAsItComesIsNew() {
        Page saved = web.get(FORM).formFor("SingleBug.action")
                .set("bug.shortDescription", "Status check").set("bug.longDescription", "Left as offered")
                .submit("save");

        assertThat(saved.status()).isEqualTo(302);
        Bug bug = bugs.findAll().stream().filter(b -> "Status check".equals(b.getShortDescription())).findFirst().orElseThrow();
        assertThat(bug.getStatus()).isEqualTo(Status.New);
    }

    @Test
    void BUG027_aTypedBugIdThatIsNotANumberIsNamedInTheError() {
        // DEV-016: the original said "The number Bug is not a valid Bug ID".
        Page form = web.get(FORM + "?bug=abc");

        assertThat(errors(form)).isEqualTo("The number abc is not a valid Bug ID");
        Element id = form.doc().selectFirst("input[name=bug]");
        assertThat(id.val()).isEqualTo("abc");
        assertThat(id.hasClass("error")).isTrue();
    }

    @Test
    void BUG027_markupInATypedIdIsShownAsTyped() {
        Page form = web.get(FORM + "?bug=%3Ci%3Ex%26amp;");

        assertThat(errors(form)).isEqualTo("The number <i>x&amp; is not a valid Bug ID");
        assertThat(form.doc().select("#pageContent ol i")).isEmpty();
    }

    @Test
    void BUG027_aSaveWithBadComponentAndOwnerIdsNamesTheValues() {
        Page back = web.get(FORM + "?bug=2").formFor("SingleBug.action")
                .set("bug.component", "<i>c").set("bug.owner", "<b>x").submit("save");

        assertThat(back.status()).isEqualTo(200);
        assertThat(errors(back)).isEqualTo("The number <i>c is not a valid Component ID / The number <b>x is not a valid Person ID");
        assertThat(back.doc().select("#pageContent ol b, #pageContent ol i")).isEmpty();
    }

    @Test
    void BUG035_fieldsInTheAddressDoNotChangeTheBug() {
        // DEV-023: the original bound every field the address named to the stored bug, with no save.
        String before = bugs.find(3).orElseThrow().getShortDescription();

        Page form = web.get(FORM + "?bug=3&bug.shortDescription=HACKED&bug.priority=Trivial&bug.dueDate=2026-12-31");

        Bug after = bugs.find(3).orElseThrow();
        assertThat(after.getShortDescription()).isEqualTo(before);
        assertThat(after.getDueDate()).isNull();
        assertThat(form.doc().selectFirst("input[name=bug.shortDescription]").val()).isEqualTo(before);
    }

    @Test
    void BUG036_anAttachmentsNameAndPreviewAreShownAsText() {
        // DEV-019: the original printed the file's name and its first 30 characters as markup.
        Attachment file = new Attachment();
        file.setName("<i>notes</i>.html");
        file.setContentType("text/html");
        byte[] data = "<b>bold</b><script>x()</script>".getBytes(StandardCharsets.UTF_8);
        file.setData(data);
        file.setSize(data.length);
        bugs.save(bugs.find(1).orElseThrow(), file);

        Document form = web.get(FORM + "?bug=1").doc();

        Element cell = form.select("table.leftRightForm tr").last().selectFirst("td");
        assertThat(cell.select("i, b, script")).isEmpty();
        String preview = new String(data, 0, 30, StandardCharsets.UTF_8) + "...";
        assertThat(cell.text()).startsWith("<i>notes</i>.html (" + data.length + " bytes) - " + preview);
        assertThat(cell.selectFirst("a").attr("href")).isEqualTo("/examples/attachment/1/0");
    }

    @Test
    void BUG037_errorsForwardedFromStripesAreListedByFieldNameAsStripesDid() {
        // W3.S4's LegacyForms listed them in hash order: owner before component here.
        Page back = web.get(FORM + "?bug=2").formFor("SingleBug.action")
                .set("bug.owner", "x").set("bug.component", "y").set("bug.dueDate", "z").set("bug.shortDescription", "")
                .submit("save");

        assertThat(errors(back)).isEqualTo("The number y is not a valid Component ID / The value (z) entered in field Due Date"
                + " must be a valid date / The number x is not a valid Person ID / Short Description is a required field");
    }
}
