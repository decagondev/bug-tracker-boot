package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Date;
import java.util.List;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The single bug save's legacy defects, fixed when it moved to Spring MVC (W3.S6). Each test failed on
 * the Stripes save first.
 */
class BugSaveRegressionTest extends BugzookyWebTest {

    private static final String FORM = "/bugzooky/SingleBug.action";

    @Autowired
    BugService bugs;

    @Autowired
    ComponentService components;

    @Autowired
    PersonService people;

    @BeforeEach
    void login() {
        loginAs("scooby", "scooby");
    }

    private StripesForm form(int id) {
        return web.get(FORM + "?bug=" + id).formFor("SingleBug.action");
    }

    private static String errors(Page page) {
        return String.join(" / ", page.doc().select("#pageContent ol > li").eachText());
    }

    private static Element selectedOption(Document doc, String name) {
        return doc.selectFirst("select[name=" + name + "] option[selected]");
    }

    private record Fields(String shortDescription, String longDescription, Priority priority, Float percentComplete,
            Date dueDate, Integer component, Integer owner, Date openDate) {
        static Fields of(Bug bug) {
            return new Fields(bug.getShortDescription(), bug.getLongDescription(), bug.getPriority(), bug.getPercentComplete(),
                    bug.getDueDate(), bug.getComponent() == null ? null : bug.getComponent().getId(),
                    bug.getOwner() == null ? null : bug.getOwner().getId(), bug.getOpenDate());
        }
    }

    private Fields stored(int id) {
        return Fields.of(bugs.find(id).orElseThrow());
    }

    @Test
    void BUG023_aRejectedSaveChangesNothing() {
        // DEV-013: the original bound every field that converted onto the stored bug, then refused the save.
        Fields before = stored(1);

        Page back = form(1).set("bug.shortDescription", "Rejected change").set("bug.priority", "Low")
                .set("bug.dueDate", "31/12/2030").set("bug.percentComplete", "150%").submit("save");

        assertThat(back.status()).isEqualTo(200);
        assertThat(errors(back)).isEqualTo("Percent Complete must be a number between 0 and 100");
        assertThat(stored(1)).isEqualTo(before);
        assertThat(back.doc().selectFirst("input[name=bug.shortDescription]").val()).as("the form still shows it")
                .isEqualTo("Rejected change");
    }

    @Test
    void BUG023_aMissingRequiredFieldKeepsTheOtherChangesOutToo() {
        Fields before = stored(2);

        Page back = form(2).set("bug.shortDescription", "").set("bug.owner", "1").set("bug.dueDate", "31/12/2030")
                .submit("save");

        assertThat(errors(back)).isEqualTo("Short Description is a required field");
        assertThat(stored(2)).isEqualTo(before);
    }

    @Test
    void BUG024_theEditFormKeepsADeletedComponentAndOwnerSelected() {
        // DEV-015: the original selected nothing, so the browser showed (and sent) the first option.
        components.saveAndDelete(List.of(), new int[] {2});
        people.saveAndDelete(List.of(), new int[] {4});

        Document doc = web.get(FORM + "?bug=1").doc();

        assertThat(selectedOption(doc, "bug.component")).isNotNull().extracting(e -> e.val(), Element::text)
                .containsExactly("2", "Component 2");
        assertThat(selectedOption(doc, "bug.owner")).isNotNull().extracting(e -> e.val(), Element::text)
                .containsExactly("4", bugs.find(1).orElseThrow().getOwner().getUsername());
    }

    @Test
    void BUG024_savingTheBugUntouchedKeepsThem() {
        components.saveAndDelete(List.of(), new int[] {2});
        people.saveAndDelete(List.of(), new int[] {4});
        Fields before = stored(1);

        Page saved = form(1).submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(stored(1)).isEqualTo(before);
        assertThat(bugs.find(1).orElseThrow().getComponent().getName()).isEqualTo("Component 2");
    }

    @Test
    void aDeletedComponentIsStillNotOfferedForOtherBugs() {
        components.saveAndDelete(List.of(), new int[] {2});
        people.saveAndDelete(List.of(), new int[] {4});

        Document add = web.get(FORM).doc();

        assertThat(add.select("select[name=bug.component] option").eachAttr("value")).doesNotContain("2");
        assertThat(add.select("select[name=bug.owner] option").eachAttr("value")).doesNotContain("4");
    }

    @Test
    void BUG035_aPostNamingNoEventChangesNothing() {
        // DEV-023: Stripes' default handler bound every field onto the stored bug, without validating.
        Fields before = stored(2);

        Page shown = form(2).set("bug.shortDescription", "No event").set("bug.percentComplete", "900%").submitWithoutButton();

        assertThat(shown.status()).isEqualTo(200);
        assertThat(stored(2)).isEqualTo(before);
        assertThat(shown.doc().selectFirst("input[name=bug.shortDescription]").val()).isEqualTo(before.shortDescription());
    }

    @Test
    void BUG038_aSaveCannotChangeTheBugsIdOrOpenDate() {
        // The form has neither field, but the original bound any property of the bug a post named.
        Date opened = bugs.find(3).orElseThrow().getOpenDate();

        Page saved = form(3).add("bug.id", "77").add("bug.openDate", "01/01/1999").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(bugs.find(77)).isEmpty();
        assertThat(bugs.find(3)).hasValueSatisfying(bug -> assertThat(bug.getOpenDate()).isEqualTo(opened));
    }
}
