package com.legacytonew.bugzooky.web.mvc.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The people form's save on Spring MVC (W3.S10), each expectation taken from the Stripes save it replaces,
 * probed with browser-shaped posts on the W3.S9 build (the baseline can't save people, BUG-021), apart from
 * the deviations named.
 */
class PeopleSaveTest extends BugzookyWebTest {

    private static final String ADMIN = AdministerController.COMPONENTS;
    private static final String NEW = "people[6]";
    private static final String PASSWORD_REQUIRED = "People Password is a required field";

    @Autowired
    PersonService people;

    @Autowired
    ComponentService components;

    @BeforeEach
    void login() {
        loginAs("scooby", "scooby");
    }

    private StripesForm form() {
        return web.get(ADMIN).formFor("AdministerPeople.action");
    }

    /** The new row filled in with a valid person. */
    private StripesForm withNewPerson(String username) {
        return form().set(NEW + ".username", username).set(NEW + ".firstName", "New").set(NEW + ".lastName", "Person")
                .set(NEW + ".password", "secret1");
    }

    private List<String> stored() {
        return people.findAll().stream()
                .map(p -> p.getId() + "=" + p.getUsername() + "," + p.getFirstName() + "," + p.getLastName() + "," + p.getEmail())
                .toList();
    }

    private static List<String> errors(Page page) {
        return page.doc().select("form[action$=AdministerPeople.action] ol > li").eachText();
    }

    private static Element peopleForm(Document doc) {
        return doc.selectFirst("form[action$=AdministerPeople.action]");
    }

    /**
     * Each row of the people form as "id|hidden|box|username,firstName,lastName,email|password": a field with
     * no value is "-", a flagged one ends in "!", a ticked box in "x", and the password column is "pw" when it
     * has a box.
     */
    private static List<String> rows(Document doc) {
        return peopleForm(doc).select("tr:has(td)").stream().map(tr -> {
            Element box = tr.selectFirst("input[type=checkbox]");
            Element hidden = tr.selectFirst("input[type=hidden]");
            List<String> texts = tr.select("input[type=text]").stream()
                    .map(i -> (i.hasAttr("value") ? i.val() : "-") + (i.hasClass("error") ? "!" : "")).toList();
            Element password = tr.selectFirst("input[type=password]");
            return tr.selectFirst("td:eq(1)").text() + "|" + (hidden == null ? "-" : hidden.val() + (hidden.hasClass("error") ? "!" : ""))
                    + "|" + (box == null ? "-" : box.val() + (box.hasAttr("checked") ? "x" : "")) + "|" + String.join(",", texts) + "|"
                    + (password == null ? "" : "pw" + (password.hasClass("error") ? "!" : ""));
        }).toList();
    }

    @Test
    void aGoodSaveRenamesAddsAndDeletesThenComesBackToThePeopleAddress() {
        Page saved = withNewPerson("newbie").set("people[1].firstName", "Norville").add("deleteIds", "3").submit("Save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(saved.location()).hasValue(web.resolve(AdministerController.PEOPLE).toString());
        assertThat(stored()).containsExactly("0=scooby,Scooby,Doo,scooby@mystery.machine.tv",
                "1=shaggy,Norville,Rogers,shaggy@mystery.machine.tv", "2=scrappy,Scrappy,Doo,scrappy@mystery.machine.tv",
                "4=velma,Velma,Dinkly,velma@mystery.machine.tv", "5=fred,Fred,Jones,fred@mystery.machine.tv",
                "6=newbie,New,Person,null");
        assertThat(people.passwordMatches(people.find(6).orElseThrow(), "secret1")).isTrue();
    }

    @Test
    void anUnchangedSaveChangesNothing() {
        List<String> before = stored();

        assertThat(form().submit("Save").status()).isEqualTo(302);
        assertThat(stored()).isEqualTo(before);
    }

    @Test
    void valuesAreTrimmedAndTheEmailKeepsItsCase() {
        form().set(NEW + ".username", "  newbie  ").set(NEW + ".firstName", " New ").set(NEW + ".lastName", " Bie ")
                .set(NEW + ".email", " NEW@Bie.TV ").set(NEW + ".password", " secret1 ").submit("Save");

        Person added = people.find(6).orElseThrow();
        assertThat(List.of(added.getUsername(), added.getFirstName(), added.getLastName(), added.getEmail()))
                .containsExactly("newbie", "New", "Bie", "NEW@Bie.TV");
        assertThat(people.passwordMatches(added, "secret1")).as("stored as a hash (RISK-001)").isTrue();
    }

    @Test
    void anEmailIsReadAsJavaMailReadsOneAddress() {
        form().set("people[0].email", "Scooby <scoob@mystery.tv>").set("people[1].email", "shag@b")
                .set("people[2].email", "scrap@b.tv (pup)").submit("Save");

        assertThat(people.find(0).orElseThrow().getEmail()).isEqualTo("scoob@mystery.tv");
        assertThat(people.find(1).orElseThrow().getEmail()).as("no domain rule").isEqualTo("shag@b");
        assertThat(people.find(2).orElseThrow().getEmail()).isEqualTo("scrap@b.tv");
    }

    @Test
    void aBadEmailNamesTheValueEscapedAndShowsItBack() {
        Page back = form().set("people[0].email", "<i>x").set("people[1].email", "a3@@b.tv").submit("Save");

        assertThat(back.status()).isEqualTo(200);
        assertThat(errors(back)).containsExactly("The value (<i>x) entered is not a valid email address",
                "The value (a3@@b.tv) entered is not a valid email address");
        assertThat(back.body()).contains("The value (&lt;i&gt;x) entered");
        assertThat(rows(back.doc()).get(0)).isEqualTo("0|0|0|scooby,Scooby,Doo,<i>x!|");
    }

    @Test
    void aBlankEmailClearsItAndAnEmailNotSentIsKept() {
        form().set("people[0].email", "  ").remove("people[1].email").submit("Save");

        assertThat(people.find(0).orElseThrow().getEmail()).isNull();
        assertThat(people.find(1).orElseThrow().getEmail()).isEqualTo("shaggy@mystery.machine.tv");
    }

    @Test
    void theLengthRulesAreStripes() {
        Page back = form().set("people[0].username", "ab").set("people[1].username", "a".repeat(16))
                .set("people[2].firstName", "f".repeat(26)).set("people[3].lastName", "l".repeat(26)).submit("Save");

        assertThat(errors(back)).containsExactly("People First Name must be no more than 25 characters long",
                "People Last Name must be no more than 25 characters long", "People Username must be at least 3 characters long",
                "People Username must be no more than 15 characters long");
    }

    @Test
    void theLimitsThemselvesAreAllowed() {
        Page saved = form().set("people[0].username", "abc").set("people[1].username", "a".repeat(15))
                .set("people[2].firstName", "f".repeat(25)).set("people[3].lastName", "l".repeat(25))
                .set(NEW + ".username", "pwmin").set(NEW + ".firstName", "P").set(NEW + ".lastName", "W")
                .set(NEW + ".password", "123456").submit("Save");

        assertThat(saved.status()).isEqualTo(302);
        Page again = form().set("people[7].username", "pwmax").set("people[7].firstName", "P").set("people[7].lastName", "W")
                .set("people[7].password", "p".repeat(20)).submit("Save");
        assertThat(again.status()).isEqualTo(302);
        assertThat(people.passwordMatches(people.find(7).orElseThrow(), "p".repeat(20))).isTrue();
    }

    @Test
    void everyFieldButTheEmailIsRequiredOnEveryRowSentOrNot() {
        StripesForm form = form();
        form.remove("people[1].firstName").remove("people[1].lastName");
        Page back = form.set("people[0].username", "").submit("Save");

        assertThat(errors(back)).containsExactly("People First Name is a required field", "People Last Name is a required field",
                "People Username is a required field");
        assertThat(people.find(1).orElseThrow().getFirstName()).isEqualTo("Shaggy");
    }

    @Test
    void aNewPersonsPasswordMustBeSixToTwentyCharacters() {
        Page shortOne = withNewPerson("newbie").set(NEW + ".password", "12345").submit("Save");
        Page longOne = withNewPerson("newbie").set(NEW + ".password", "p".repeat(21)).submit("Save");
        Page none = withNewPerson("newbie").set(NEW + ".password", "  ").submit("Save");

        assertThat(errors(shortOne)).containsExactly("People Password must be at least 6 characters long");
        assertThat(errors(longOne)).containsExactly("People Password must be no more than 20 characters long");
        assertThat(errors(none)).containsExactly(PASSWORD_REQUIRED);
        assertThat(people.findAll()).hasSize(6);
    }

    @Test
    void thePasswordIsNeverShownBack() {
        Page back = withNewPerson("ab").submit("Save");

        assertThat(back.doc().select("input[type=password]")).allSatisfy(p -> assertThat(p.hasAttr("value")).isFalse());
        assertThat(back.body()).doesNotContain("secret1");
    }

    @Test
    void aFieldSentTwiceTakesItsFirstValue() {
        form().set("people[1].firstName", "First").add("people[1].firstName", "Second").submit("Save");

        assertThat(people.find(1).orElseThrow().getFirstName()).isEqualTo("First");
    }

    @Test
    void aFailedSaveShowsTheStoredValueOfAFieldTheRowDidntSend() {
        Page back = form().remove("people[1].email").set("people[0].firstName", "").submit("Save");

        assertThat(errors(back)).containsExactly("People First Name is a required field");
        assertThat(rows(back.doc()).get(1)).isEqualTo("1|1|1|shaggy,Shaggy,Rogers,shaggy@mystery.machine.tv|");
    }

    @Test
    void anExistingPersonsPasswordIsKeptBySavingTheirRow() {
        form().set("people[1].firstName", "Norville").submit("Save");

        assertThat(people.passwordMatches(people.find(1).orElseThrow(), "shaggy")).isTrue();
    }

    @Test
    void errorsAreGroupedByColumnRequiredFirstAndListedOnce() {
        Page back = form().set("people[0].username", "ab").set("people[1].username", "").set("people[2].username", "ab")
                .set("people[3].email", "bad").set("people[4].email", "bad").submit("Save");

        assertThat(errors(back)).containsExactly("The value (bad) entered is not a valid email address",
                "People Username is a required field", "People Username must be at least 3 characters long");
    }

    @Test
    void aFailedNewRowThatBoundAValueIsKeptAsARowWithNoId() {
        Page back = form().set(NEW + ".firstName", "X").set(NEW + ".email", "bad").submit("Save");

        assertThat(errors(back)).containsExactly("The value (bad) entered is not a valid email address",
                "People Last Name is a required field", PASSWORD_REQUIRED, "People Username is a required field");
        List<String> rows = rows(back.doc());
        assertThat(rows).hasSize(8);
        assertThat(rows.get(6)).as("the original wrote \"null\" as its id (BUG-045)").isEqualTo("|||!,X,!,bad!|pw!");
        assertThat(rows.get(7)).isEqualTo("|-|-|-,-,-,-|pw");
        assertThat(back.doc().select("input[name=people[7].username]")).hasSize(1);
    }

    @Test
    void aFailedNewRowThatBoundNothingComesBackAsTheBlankRow() {
        Page back = form().set(NEW + ".username", "ab").submit("Save");

        assertThat(errors(back)).containsExactly("People First Name is a required field", "People Last Name is a required field",
                PASSWORD_REQUIRED, "People Username must be at least 3 characters long");
        List<String> rows = rows(back.doc());
        assertThat(rows).hasSize(7);
        assertThat(rows.get(6)).isEqualTo("|-|-|ab!,!,!,-|pw!");
    }

    @Test
    void aRowThatBoundNothingBeforeAKeptOneIsAnEmptyItemAndLaterRowsAreDropped() {
        Page back = form().set(NEW + ".username", "ab").set("people[7].username", "seven").set("people[7].firstName", "S")
                .set("people[7].lastName", "V").set("people[7].password", "secret7").set("people[8].username", "ab")
                .set("people[9].username", "zz").submit("Save");

        List<String> rows = rows(back.doc());
        assertThat(rows.subList(6, rows.size())).containsExactly("|||ab!,!,!,-|pw!", "|||seven,S,V,-|pw", "|-|-|ab!,-!,-!,-|pw!");
        assertThat(back.body()).as("a later row that bound nothing").doesNotContain("value=\"zz\"");
    }

    @Test
    void aBadIdIsNamedAndTheRowIsANewPerson() {
        Page back = form().set("people[2]", "abc").set("people[2].firstName", "S").submit("Save");

        assertThat(errors(back)).containsExactly("The number abc is not a valid Person ID", PASSWORD_REQUIRED);
        assertThat(rows(back.doc()).get(2)).isEqualTo("|abc!||scrappy,S,Doo,scrappy@mystery.machine.tv|pw!");
        assertThat(people.find(2).orElseThrow().getFirstName()).isEqualTo("Scrappy");
    }

    @Test
    void aBadIdIsNamedEscaped() {
        Page back = form().set("people[2]", "<b>").submit("Save");

        assertThat(errors(back)).containsExactly("The number <b> is not a valid Person ID", PASSWORD_REQUIRED);
        assertThat(back.body()).contains("The number &lt;b&gt; is not").doesNotContain("The number <b>");
    }

    @Test
    void aBlankDeleteBoxIsIgnored() {
        assertThat(form().add("deleteIds", " ").add("deleteIds", "").submit("Save").status()).isEqualTo(302);
        assertThat(people.findAll()).hasSize(6);
    }

    @Test
    void anIdThatFindsNoOneAddsAPerson() {
        form().set("people[5]", "77").set("people[5].username", "freddy").set("people[5].password", "secret5").submit("Save");

        assertThat(stored()).contains("5=fred,Fred,Jones,fred@mystery.machine.tv", "6=freddy,Fred,Jones,fred@mystery.machine.tv");
        assertThat(people.find(77)).isEmpty();
    }

    @Test
    void aPostWithNoRowsLacksTheRequiredFields() {
        StripesForm form = form();
        for (int row = 0; row <= 6; row++) {
            for (String field : List.of("", ".username", ".firstName", ".lastName", ".email", ".password")) {
                form.remove("people[" + row + "]" + field);
            }
        }
        Page back = form.submit("Save");

        assertThat(errors(back)).containsExactly("People First Name is a required field", "People Last Name is a required field",
                PASSWORD_REQUIRED, "People Username is a required field");
        assertThat(rows(back.doc())).containsExactly("|-|-|-,-,-,-|pw");
        assertThat(people.findAll()).hasSize(6);
    }

    @Test
    void aFieldTheFormDoesntHaveIsIgnoredEvenOnABlankRow() {
        Page saved = form().add("people[2].id", "99").add("people[6].foo", "bar").add("people[1].password", "newpass1").submit("Save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(people.findAll()).hasSize(6);
        assertThat(people.passwordMatches(people.find(1).orElseThrow(), "shaggy")).isTrue();
    }

    @Test
    void theBoxesAreReadAsWholeNumbersAndTickedAsSent() {
        Page back = form().set("people[0].username", "ab").add("deleteIds", "02").submit("Save");

        assertThat(peopleForm(back.doc()).select("input[name=deleteIds][checked]").eachAttr("value")).containsExactly("2");
    }

    @Test
    void aBadBoxIsNamedFlagsThePeopleBoxesAndTicksThemAsTyped() {
        Page back = form().add("deleteIds", "x").add("deleteIds", "3").submit("Save");

        assertThat(errors(back)).containsExactly("The value (x) entered in field Delete Ids must be a valid number");
        assertThat(peopleForm(back.doc()).select("input[name=deleteIds]")).allSatisfy(b -> assertThat(b.hasClass("error")).isTrue());
        assertThat(peopleForm(back.doc()).select("input[name=deleteIds][checked]").eachAttr("value")).containsExactly("3");
        assertThat(people.findAll()).hasSize(6);
    }

    @Test
    void anOutOfRangeBoxIsNamedWithTheRange() {
        Page back = form().add("deleteIds", "2147483648").submit("Save");

        assertThat(errors(back)).containsExactly(
                "The value (2147483648) entered in field Delete Ids was out of the range -2,147,483,648 to 2,147,483,647");
    }

    @Test
    void anyoneCanBeDeletedTheLoggedInUserToo() {
        Page saved = form().add("deleteIds", "0").add("deleteIds", "2").submit("Save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(people.find(0)).isEmpty();
        assertThat(people.find(2)).isEmpty();
        assertThat(web.get("/bugzooky/BugList.action").status()).as("the session keeps its user").isEqualTo(200);
    }

    @Test
    void withNobodyLeftAPersonCanBeAdded() {
        people.saveAndDelete(List.of(), people.findAll().stream().mapToInt(Person::getId).toArray());
        Page admin = web.get(ADMIN);
        assertThat(rows(admin.doc())).as("the JSP wrote people[] here (DEV-027)").containsExactly("|-|-|-,-,-,-|pw");

        Page saved = admin.formFor("AdministerPeople.action").set("people[0].username", "back").set("people[0].firstName", "B")
                .set("people[0].lastName", "K").set("people[0].password", "secret1").submit("Save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(stored()).containsExactly("6=back,B,K,null");
    }

    @Test
    void renamingTheLoggedInUserRenamesThemInTheHeader() {
        form().set("people[0].firstName", "Scoob").submit("Save");

        assertThat(web.get(ADMIN).doc().select("#loginInfo").text()).startsWith("Welcome: Scoob Doo");
    }

    @Test
    void BUG044_aUsernameSomeoneElseHasIsRefusedInAnyCase() {
        List<String> before = stored();
        Page saved = withNewPerson("SHAGGY").submit("Save");

        assertThat(saved.status()).isEqualTo(200);
        assertThat(errors(saved)).containsExactly("The Username 'SHAGGY' is already taken.");
        assertThat(stored()).isEqualTo(before);
    }

    @Test
    void BUG044_renamingSomeoneToAnotherPersonsUsernameIsRefused() {
        Page saved = form().set("people[0].username", "Shaggy").submit("Save");

        assertThat(errors(saved)).containsExactly("The Username 'Shaggy' is already taken.");
    }

    @Test
    void aPersonBeingDeletedFreesTheirUsernameEvenWhenTheirRowIsntSent() {
        StripesForm form = form();
        for (String field : List.of("", ".username", ".firstName", ".lastName", ".email")) {
            form.remove("people[5]" + field);
        }
        Page saved = form.add("deleteIds", "5").set("people[0].username", "fred").submit("Save");

        assertThat(saved.status()).as(errors(saved).toString()).isEqualTo(302);
        assertThat(people.find(0).orElseThrow().getUsername()).isEqualTo("fred");
        assertThat(people.find(5)).isEmpty();
    }

    @Test
    void aPersonMayChangeTheCaseOfTheirOwnUsername() {
        assertThat(form().set("people[1].username", "SHAGGY").submit("Save").status()).isEqualTo(302);
        assertThat(people.find(1).orElseThrow().getUsername()).isEqualTo("SHAGGY");
    }

    @Test
    void theEventCanBeNamedOrAnImageButtonAndTheComponentsButtonIsIgnored() {
        form().set("people[0].firstName", "By name").add("_eventName", "Save").submitWithoutButton();
        form().set("people[1].firstName", "By image").add("Save.x", "3").add("Save.y", "4").submitWithoutButton();
        form().set("people[2].firstName", "Both").add("save", "x").submit("Save");

        assertThat(stored()).extracting(p -> p.split(",")[1]).startsWith("By name", "By image", "Both");
    }

    @Test
    void aPostNoPageCouldSendIsRefusedAndChangesNothing() {
        Page noSourcePage = form().set("people[0].firstName", "x1x").remove("_sourcePage").submit("Save");
        Page forged = form().set("people[0].firstName", "x2x").set("_sourcePage", AdministerController.PEOPLE).submit("Save");
        Page unknownEvent = form().set("people[0].firstName", "x3x").add("_eventName", "delete").submitWithoutButton();
        Page view = form().set("people[0].firstName", "x4x").add("view", "").submit("Save");

        assertThat(List.of(noSourcePage.status(), forged.status(), unknownEvent.status(), view.status())).containsOnly(400);
        assertThat(people.find(0).orElseThrow().getFirstName()).isEqualTo("Scooby");
    }

    @Test
    void aFailedPeopleSaveShowsTheComponentsAsStored() {
        components.find(1).orElseThrow();
        Page back = form().set("people[0].username", "ab").submit("Save");

        Element comps = back.doc().selectFirst("form[action$=AdministerComponents.action]");
        assertThat(comps.select("input[type=text]").eachAttr("value")).startsWith("Component 0", "Component 1");
        assertThat(comps.select(".error")).isEmpty();
    }
}
