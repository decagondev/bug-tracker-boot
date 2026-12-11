package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Date;
import java.util.List;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The bulk add/edit page's legacy defects, fixed when it moved to Spring MVC (W3.S8). Each test failed on
 * the Stripes page first. The single form had the same defects and lost them in W3.S5 and W3.S6.
 */
class BulkSaveRegressionTest extends BugzookyWebTest {

    private static final String BULK = "/bugzooky/MultiBug.action";
    private static final String LONG = "A long description of 25+ characters";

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

    private StripesForm bulkAdd() {
        return web.get(BULK).formFor("MultiBug.action");
    }

    private StripesForm bulkEdit(int... ids) {
        StripesForm list = web.get("/bugzooky/BugList.action").formFor("MultiBug.action");
        for (int id : ids) {
            list.add("bugs", String.valueOf(id));
        }
        return list.submit("view").formFor("MultiBug.action");
    }

    private static StripesForm row(StripesForm form, int row, String shortDescription) {
        String p = "bugs[" + row + "].";
        return form.set(p + "component", "1").set(p + "owner", "2").set(p + "priority", "Low")
                .set(p + "shortDescription", shortDescription).set(p + "longDescription", LONG);
    }

    private static String errors(Page page) {
        return String.join(" / ", page.doc().select("#pageContent ol > li").eachText());
    }

    private record Fields(String shortDescription, String longDescription, Priority priority, Status status,
            Float percentComplete, Integer component, Integer owner, Date openDate) {
        static Fields of(Bug bug) {
            return new Fields(bug.getShortDescription(), bug.getLongDescription(), bug.getPriority(), bug.getStatus(),
                    bug.getPercentComplete(), bug.getComponent() == null ? null : bug.getComponent().getId(),
                    bug.getOwner() == null ? null : bug.getOwner().getId(), bug.getOpenDate());
        }
    }

    private Fields stored(int id) {
        return Fields.of(bugs.find(id).orElseThrow());
    }

    @Test
    void BUG040_aBlankRowAboveAFilledOneIsSkipped() {
        // DEV-025: the original put an empty slot in its list for each blank row above, and the save failed on it.
        int before = bugs.findAll().size();

        Page saved = row(bulkAdd(), 2, "Third row only").submit("save");

        assertThat(saved.status()).as(saved.body()).isEqualTo(302);
        assertThat(bugs.findAll()).hasSize(before + 1)
                .anySatisfy(bug -> assertThat(bug.getShortDescription()).isEqualTo("Third row only"));
    }

    @Test
    void BUG040_aRowOfSpacesAboveAFilledOneIsBlankToo() {
        int before = bugs.findAll().size();

        Page saved = row(bulkAdd().set("bugs[0].shortDescription", "   ").set("bugs[0].longDescription", "  "), 1, "Second row")
                .submit("save");

        assertThat(saved.status()).as(saved.body()).isEqualTo(302);
        assertThat(bugs.findAll()).hasSize(before + 1);
    }

    @Test
    void BUG023_aRejectedBulkSaveChangesNoBug() {
        // DEV-013: the original bound every row onto the stored bugs, then refused the save.
        Fields one = stored(1);
        Fields three = stored(3);

        Page back = bulkEdit(1, 3).set("bugs[0].shortDescription", "Rejected change").set("bugs[0].priority", "Trivial")
                .set("bugs[1].longDescription", "too short").submit("save");

        assertThat(back.status()).isEqualTo(200);
        assertThat(errors(back)).isEqualTo("Long Description must be at least 25 characters long");
        assertThat(stored(1)).isEqualTo(one);
        assertThat(stored(3)).isEqualTo(three);
    }

    @Test
    void BUG038_aBulkSaveCanChangeOnlyThePagesFields() {
        // DEV-024: the original bound any property of the bug that a post named.
        Fields before = stored(4);

        Page saved = bulkEdit(4).set("bugs[0].shortDescription", "Crafted").add("bugs[0].id", "77")
                .add("bugs[0].openDate", "01/01/1999").add("bugs[0].status", "Closed").add("bugs[0].percentComplete", "5")
                .submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(bugs.find(77)).isEmpty();
        Fields after = stored(4);
        assertThat(after.shortDescription()).isEqualTo("Crafted");
        assertThat(after.openDate()).isEqualTo(before.openDate());
        assertThat(after.status()).isEqualTo(before.status());
        assertThat(after.percentComplete()).isEqualTo(before.percentComplete());
    }

    @Test
    void BUG035_fieldsInTheBulkPagesAddressDoNotChangeABug() {
        // DEV-023: Stripes bound the address onto the stored bug before showing the page.
        Fields before = stored(2);

        Page shown = web.get(BULK + "?bugs%5B0%5D=2&bugs%5B0%5D.shortDescription=LINKED&bugs%5B0%5D.priority=Trivial");

        assertThat(shown.status()).isEqualTo(200);
        assertThat(stored(2)).isEqualTo(before);
        assertThat(shown.doc().select("textarea[name=bugs[0].shortDescription]").text()).isEqualTo(before.shortDescription());
    }

    @Test
    void BUG035_aLinkCannotSaveBugs() {
        // Stripes ran any event a GET named, so a link could save a bug for whoever followed it.
        Fields before = stored(3);

        Page shown = web.get(BULK + "?save=&bugs%5B0%5D=3&bugs%5B0%5D.shortDescription=SAVEDBYLINK"
                + "&bugs%5B0%5D.longDescription=A%20long%20description%20of%2025%2B%20characters&bugs%5B0%5D.component=1"
                + "&bugs%5B0%5D.owner=1&bugs%5B0%5D.priority=Low");

        assertThat(shown.status()).isEqualTo(200);
        assertThat(stored(3)).isEqualTo(before);
    }

    @Test
    void BUG035_aPostNamingNoButtonChangesNothing() {
        Fields before = stored(1);

        Page shown = bulkEdit(1).set("bugs[0].shortDescription", "No button").submitWithoutButton();

        assertThat(shown.status()).isEqualTo(200);
        assertThat(stored(1)).isEqualTo(before);
        assertThat(shown.doc().select("textarea[name=bugs[0].shortDescription]").text()).isEqualTo(before.shortDescription());
    }

    @Test
    void BUG024_bulkEditKeepsADeletedComponentAndOwner() {
        // DEV-015: the original selected "Select One", so saving the row untouched failed as required.
        components.saveAndDelete(List.of(), new int[] {2});
        people.saveAndDelete(List.of(), new int[] {4});
        Fields before = stored(1);

        Page saved = bulkEdit(1).submit("save");

        assertThat(saved.status()).as(errors(saved)).isEqualTo(302);
        assertThat(stored(1)).isEqualTo(before);
        assertThat(bugs.find(1).orElseThrow().getComponent().getName()).isEqualTo("Component 2");
    }

    @Test
    void RISK005_aGapInTheRowNumbersIsNotAServerError() {
        int before = bugs.findAll().size();

        Page saved = bulkAdd().add("bugs[7].component", "1").add("bugs[7].owner", "1").add("bugs[7].priority", "Low")
                .add("bugs[7].shortDescription", "Row seven").add("bugs[7].longDescription", LONG).submit("save");

        assertThat(saved.status()).as(saved.body()).isEqualTo(302);
        assertThat(bugs.findAll()).hasSize(before + 1);
    }

    @Test
    void RISK005_aPostNamingBothButtonsIsRefusedNotAServerError() {
        Page refused = bulkEdit(1).add("view", "Bulk Edit").submit("save");

        assertThat(refused.status()).isEqualTo(400);
    }
}
