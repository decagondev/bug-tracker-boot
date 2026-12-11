package com.legacytonew.bugzooky.web.mvc.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The components form's save on Spring MVC (W3.S9), each expectation taken from the Stripes save it replaces,
 * probed with browser-shaped posts on the W3.S8 build and {@code baseline/wave-0}, apart from the deviations
 * named.
 */
class ComponentSaveTest extends BugzookyWebTest {

    private static final String ADMIN = AdministerController.COMPONENTS;
    private static final String SHORT = "Components Name must be at least 3 characters long";
    private static final String LONG = "Components Name must be no more than 25 characters long";
    private static final String REQUIRED = "Components Name is a required field";

    @Autowired
    ComponentService components;

    @BeforeEach
    void login() {
        loginAs("scooby", "scooby");
    }

    private StripesForm form() {
        return web.get(ADMIN).formFor("AdministerComponents.action");
    }

    private List<String> stored() {
        return components.findAll().stream().map(c -> c.getId() + "=" + c.getName()).toList();
    }

    private static List<String> errors(Page page) {
        return page.doc().select("form[action$=AdministerComponents.action] ol > li").eachText();
    }

    private static Element comps(Document doc) {
        return doc.selectFirst("form[action$=AdministerComponents.action]");
    }

    /** Each row of the components form as "id|hidden|box|name", ticked boxes marked with "x". */
    private static List<String> rows(Document doc) {
        return comps(doc).select("tr:has(td)").stream().map(tr -> {
            Element box = tr.selectFirst("input[type=checkbox]");
            Element hidden = tr.selectFirst("input[type=hidden]");
            Element name = tr.selectFirst("input[type=text]");
            return tr.selectFirst("td:eq(1)").text() + "|" + (hidden == null ? "-" : hidden.val()) + "|"
                    + (box == null ? "-" : box.val() + (box.hasAttr("checked") ? "x" : "")) + "|"
                    + name.attr("name") + "=" + (name.hasAttr("value") ? name.val() : "(none)");
        }).toList();
    }

    @Test
    void aGoodSaveRenamesAddsAndDeletesThenComesBack() {
        Page saved = form().set("components[1].name", "Renamed One").set("components[5].name", "Added Five").add("deleteIds", "3")
                .submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(saved.location()).hasValue(web.resolve(ADMIN).toString());
        assertThat(stored()).containsExactly("0=Component 0", "1=Renamed One", "2=Component 2", "4=Component 4", "5=Added Five");
    }

    @Test
    void namesAreTrimmedAndTheirLengthsCountedAfterwards() {
        form().set("components[0].name", " abc ").set("components[1].name", "  " + "z".repeat(25) + "  ").submit("save");

        assertThat(stored()).startsWith("0=abc", "1=" + "z".repeat(25));
    }

    @Test
    void theFirstOfTwoValuesCounts() {
        form().set("components[0].name", "First").add("components[0].name", "Second").submit("save");

        assertThat(components.find(0).orElseThrow().getName()).isEqualTo("First");
    }

    @Test
    void namesMayRepeatAndHoldMarkup() {
        form().set("components[0].name", "<b>Bold</b> & co").set("components[1].name", "Component 2").submit("save");

        assertThat(stored()).startsWith("0=<b>Bold</b> & co", "1=Component 2", "2=Component 2");
    }

    @Test
    void aRowOfSpacesIsSkipped() {
        Page saved = form().set("components[5].name", "   ").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(components.findAll()).hasSize(5);
    }

    @Test
    void aRowRenamedAndTickedIsDeleted() {
        form().set("components[1].name", "Renamed").add("deleteIds", "1").submit("save");

        assertThat(components.find(1)).isEmpty();
    }

    @Test
    void anIdThatFindsNoComponentAddsOne() {
        // A stale page: component 2 was deleted after it was shown.
        StripesForm stale = form();
        components.saveAndDelete(List.of(), new int[] {2});

        stale.set("components[2].name", "Stale Two").submit("save");

        assertThat(components.find(2)).isEmpty();
        assertThat(stored()).last().isEqualTo("5=Stale Two");
    }

    @Test
    void deleteBoxesAreReadAsStripesReadNumbers() {
        Page saved = form().add("deleteIds", " 3 ").add("deleteIds", "1,0").add("deleteIds", "(1)").add("deleteIds", "")
                .add("deleteIds", "99").add("deleteIds", "０").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(stored()).as("3, 10, -1, 99 and a full-width 0").containsExactly("1=Component 1", "2=Component 2", "4=Component 4");
    }

    @Test
    void aDeleteBoxThatIsNotANumberIsNamed() {
        // DEV-016: the original named the last box sent, so "abc" then "2" read "The value (2) ...".
        Page back = form().add("deleteIds", "abc").add("deleteIds", "2").add("deleteIds", "<b>").add("deleteIds", "abc").submit("save");

        assertThat(errors(back)).containsExactly("The value (abc) entered in field Delete Ids must be a valid number",
                "The value (<b>) entered in field Delete Ids must be a valid number");
        assertThat(back.doc().select("form ol b")).isEmpty();
        assertThat(stored()).hasSize(5);
    }

    @Test
    void aDeleteBoxOutOfRangeSaysSoInTheServersLanguage() {
        Page back = form().add("deleteIds", "99999999999").submit("save");

        assertThat(errors(back)).containsExactly(
                "The value (99999999999) entered in field Delete Ids was out of the range -2,147,483,648 to 2,147,483,647");
    }

    @Test
    void theNameRulesHaveStripesMessages() {
        Page back = form().set("components[0].name", "ab").set("components[1].name", "y".repeat(26)).set("components[2].name", "")
                .submit("save");

        assertThat(errors(back)).containsExactly(REQUIRED, SHORT, LONG);
    }

    @Test
    void theSameMessageForTheSameValueIsListedOnce() {
        Page back = form().set("components[0].name", "ab").set("components[1].name", "ab").set("components[2].name", "x").submit("save");

        assertThat(errors(back)).containsExactly(SHORT, SHORT);
        assertThat(comps(back.doc()).select("input.error").eachAttr("name"))
                .containsExactly("components[0].name", "components[1].name", "components[2].name");
    }

    @Test
    void errorsComeByKindRequiredFirstThenByRow() {
        // DEV-026: the original's order within the column followed hash codes ("ab", 26 y's, blank came back as listed).
        Page back = form().set("components[0].name", "y".repeat(26)).set("components[1].name", "").set("components[2].name", "ab")
                .set("components[3].name", "").set("components[4].name", "cd").set("components[0]", "zz").add("deleteIds", "x")
                .submit("save");

        assertThat(errors(back)).containsExactly("The number zz is not a valid Component ID", REQUIRED, LONG, SHORT, SHORT,
                "The value (x) entered in field Delete Ids must be a valid number");
    }

    @Test
    void aFailedSaveShowsWhatWasTypedWhereTheErrorsAreAndTheRestAsRead() {
        Page back = form().set("components[0].name", "  ab  ").set("components[1].name", "  Spaced  ").set("components[2].name", "")
                .add("deleteIds", "3").submit("save");

        assertThat(back.status()).isEqualTo(200);
        assertThat(rows(back.doc())).containsExactly("0|0|0|components[0].name=  ab  ", "1|1|1|components[1].name=Spaced",
                "2|2|2|components[2].name=", "3|3|3x|components[3].name=Component 3", "4|4|4|components[4].name=Component 4",
                "|-|-|components[5].name=(none)");
        assertThat(comps(back.doc()).select(".error").eachAttr("name")).containsExactly("components[0].name", "components[2].name");
    }

    @Test
    void aNewNameThatPassesBecomesARowAndANewBlankRowFollows() {
        Page back = form().set("components[0].name", "ab").set("components[5].name", "  Brand new  ").submit("save");

        assertThat(rows(back.doc())).endsWith("||||components[5].name=Brand new".replaceFirst("\\|\\|\\|\\|", "|||"),
                "|-|-|components[6].name=(none)");
        assertThat(components.findAll()).hasSize(5);
    }

    @Test
    void aNewNameWithAnErrorStaysInTheBlankRow() {
        Page back = form().set("components[5].name", "y".repeat(26)).submit("save");

        assertThat(rows(back.doc())).hasSize(6).last().isEqualTo("|-|-|components[5].name=" + "y".repeat(26));
        assertThat(comps(back.doc()).select(".error").eachAttr("name")).containsExactly("components[5].name");
    }

    @Test
    void theBoxesComeBackTickedAsReadOrAsTypedWhenOneWasBad() {
        Page read = form().set("components[0].name", "ab").add("deleteIds", "02").add("deleteIds", " 3 ").submit("save");
        Page typed = form().set("components[0].name", "ab").add("deleteIds", "1").add("deleteIds", "abc").submit("save");

        assertThat(comps(read.doc()).select("input[name=deleteIds][checked]").eachAttr("value")).containsExactly("2", "3");
        assertThat(comps(read.doc()).select("input[name=deleteIds].error")).isEmpty();
        assertThat(comps(typed.doc()).select("input[name=deleteIds][checked]").eachAttr("value")).containsExactly("1");
        assertThat(comps(typed.doc()).select("input[name=deleteIds].error")).hasSize(5);
    }

    @Test
    void whenABoxWasBadTheTicksFollowTheTypedText() {
        Page back = form().add("deleteIds", "02").add("deleteIds", "abc").submit("save");

        assertThat(errors(back)).containsExactly("The value (abc) entered in field Delete Ids must be a valid number");
        assertThat(comps(back.doc()).select("input[name=deleteIds][checked]")).as("\"02\" is no box's value").isEmpty();
    }

    @Test
    void onlyTheFirstNewRowWithAnErrorComesBack() {
        // A browser sends one new row; a hand-made second one was gone from the original's page too.
        Page back = form().set("components[5].name", "ab").add("components[6].name", "cd").submit("save");

        assertThat(errors(back)).containsExactly(SHORT, SHORT);
        assertThat(rows(back.doc())).hasSize(6).last().isEqualTo("|-|-|components[5].name=ab");
        assertThat(comps(back.doc()).select("input[name^=components[6]]")).isEmpty();
    }

    @Test
    void aFieldTheFormDoesntHaveIsIgnoredEvenOnABlankRow() {
        // DEV-024: the original refused this post as missing a name, and saved nothing either.
        Page saved = form().add("components[5].foo", "bar").add("components[5].id", "9").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(components.findAll()).hasSize(5);
    }

    @Test
    void aBadIdIsFlaggedOnItsHiddenFieldAndTheNameIsStillChecked() {
        Page back = form().set("components[1]", "<i>zz").set("components[1].name", "ab").submit("save");

        assertThat(errors(back)).containsExactly("The number <i>zz is not a valid Component ID", SHORT);
        assertThat(comps(back.doc()).select("input.error").eachAttr("name")).containsExactly("components[1]", "components[1].name");
        assertThat(rows(back.doc()).get(1)).as("nothing bound: an empty item, shown as typed").isEqualTo("|<i>zz||components[1].name=ab");
        assertThat(comps(back.doc()).select("i")).isEmpty();
    }

    @Test
    void aBadIdWithAGoodNameIsAFlaggedRow() {
        Page back = form().set("components[1]", "zz").set("components[1].name", "Good name").submit("save");

        Element hidden = comps(back.doc()).selectFirst("input[name=components[1]]");
        assertThat(hidden.val()).isEqualTo("zz");
        assertThat(hidden.hasClass("error")).isTrue();
        assertThat(rows(back.doc()).get(1)).isEqualTo("|zz||components[1].name=Good name");
    }

    @Test
    void aFailedSaveShowsThePeopleAsStored() {
        Page back = form().set("components[0].name", "ab").add("deleteIds", "1").submit("save");

        Element people = back.doc().selectFirst("form[action$=AdministerPeople.action]");
        assertThat(people.select("input[name=people[1].username]").val()).isEqualTo("shaggy");
        assertThat(people.select("[checked], .error, ol")).isEmpty();
    }

    @Test
    void aPostWithNoRowAtAllLacksTheRequiredName() {
        // Only a hand-made post sends no row; Stripes found no list to check.
        StripesForm none = form();
        for (int row = 0; row < 6; row++) {
            none.remove("components[" + row + "]").remove("components[" + row + "].name");
        }

        Page back = none.add("deleteIds", "4").submit("save");

        assertThat(errors(back)).containsExactly(REQUIRED);
        assertThat(components.find(4)).isPresent();
    }

    @Test
    void aPostNamingNoButtonShowsThePageAndChangesNothing() {
        Page shown = form().set("components[0].name", "No button").add("deleteIds", "1").submitWithoutButton();

        assertThat(shown.status()).isEqualTo(200);
        assertThat(rows(shown.doc()).get(0)).isEqualTo("0|0|0|components[0].name=Component 0");
        assertThat(stored()).hasSize(5).first().isEqualTo("0=Component 0");
    }

    @Test
    void theEventCanBeNamedOrAnImageButton() {
        form().set("components[0].name", "By name").remove("save").add("_eventName", "save").submitWithoutButton();
        form().set("components[1].name", "By image").remove("save").add("save.x", "3").add("save.y", "4").submitWithoutButton();

        assertThat(stored()).startsWith("0=By name", "1=By image");
    }

    @Test
    void aPostNoPageCouldSendIsRefusedAndChangesNothing() {
        Page noSourcePage = form().set("components[0].name", "x1x").remove("_sourcePage").submit("save");
        Page forged = form().set("components[0].name", "x2x").set("_sourcePage", "/bugzooky/AdministerBugzooky.jsp").submit("save");
        Page unknownEvent = form().set("components[0].name", "x3x").add("_eventName", "delete").submitWithoutButton();

        assertThat(List.of(noSourcePage.status(), forged.status(), unknownEvent.status())).containsOnly(400);
        assertThat(components.find(0).orElseThrow().getName()).isEqualTo("Component 0");
    }

    @Test
    void theJspsFormSavesHereToo() {
        // After a failed people save Stripes shows AdministerBugzooky.jsp, whose components form posts here.
        Page jsp = web.follow(web.get(ADMIN).formFor("AdministerPeople.action").set("people[6].username", "ab").submit("Save"));
        assertThat(jsp.doc().select("#footer a:containsOwn(View this JSP)")).isNotEmpty();

        Page saved = jsp.formFor("AdministerComponents.action").set("components[0].name", "From the JSP").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(components.find(0).map(Component::getName)).hasValue("From the JSP");
    }
}
