package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import com.legacytonew.bugzooky.support.WebClient;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The people half of the admin page (W3.S10). Each test failed on the Stripes save first, for the reason its
 * name gives; each defect was confirmed with browser-shaped posts on the build before this slice (the
 * baseline can't save people at all, BUG-021).
 */
class AdminPeopleRegressionTest extends BugzookyWebTest {

    private static final String ADMIN = "/bugzooky/AdministerComponents.action";
    /** The people form's blank row, after the seed's six people. */
    private static final String NEW = "people[6]";

    @Autowired
    PersonService people;

    @Autowired
    ComponentService components;

    @BeforeEach
    void login() {
        loginAs("scooby", "scooby");
    }

    private StripesForm peopleForm() {
        return web.get(ADMIN).formFor("AdministerPeople.action");
    }

    private static List<String> ticked(Document doc, String form) {
        return doc.select("form[action$=" + form + "] input[name=deleteIds][checked]").eachAttr("value");
    }

    private List<String> usernames() {
        return people.findAll().stream().map(Person::getUsername).toList();
    }

    @Test
    void BUG043_aFailedPeopleSaveRenamesNoComponent() {
        Page back = web.follow(peopleForm().set(NEW + ".username", "ab").add("components[1].name", "x").submit("Save"));

        assertThat(back.status()).isEqualTo(200);
        assertThat(components.find(1).orElseThrow().getName()).as("under the 3-character minimum").isEqualTo("Component 1");
    }

    @Test
    void BUG042_aFailedPeopleSaveTicksNoComponent() {
        Page back = web.follow(peopleForm().set("people[0].username", "ab").add("deleteIds", "1").add("deleteIds", "4").submit("Save"));

        assertThat(ticked(back.doc(), "AdministerPeople.action")).containsExactly("1", "4");
        assertThat(ticked(back.doc(), "AdministerComponents.action")).as("one click from deletion").isEmpty();
    }

    @Test
    void BUG042_aBadPeopleBoxIsNotAnErrorOfTheComponentsForm() {
        Page back = web.follow(peopleForm().add("deleteIds", "abc").submit("Save"));

        Document doc = back.doc();
        assertThat(doc.select("form[action$=AdministerPeople.action] ol > li").eachText())
                .containsExactly("The value (abc) entered in field Delete Ids must be a valid number");
        assertThat(doc.select("form[action$=AdministerComponents.action] ol > li")).isEmpty();
        assertThat(doc.select("form[action$=AdministerComponents.action] .error")).isEmpty();
    }

    @Test
    void BUG023_aRejectedPeopleSaveRenamesNoOne() {
        Page back = web.follow(peopleForm().set("people[0].username", "ab").set("people[1].username", "shaggy2")
                .set("people[1].email", "").submit("Save"));

        assertThat(back.status()).isEqualTo(200);
        Person shaggy = people.find(1).orElseThrow();
        assertThat(shaggy.getUsername()).as("shaggy could no longer log in as shaggy").isEqualTo("shaggy");
        assertThat(shaggy.getEmail()).isEqualTo("shaggy@mystery.machine.tv");
    }

    @Test
    void BUG038_aPostCantRenumberAPerson() {
        web.follow(peopleForm().add("people[2].id", "99").submit("Save"));

        assertThat(people.find(99)).isEmpty();
        assertThat(people.find(2).orElseThrow().getUsername()).isEqualTo("scrappy");
    }

    @Test
    void BUG038_aPostCantSetAnExistingPersonsPassword() {
        web.follow(peopleForm().add("people[1].password", "newpass1").submit("Save"));

        assertThat(people.passwordMatches(people.find(1).orElseThrow(), "shaggy")).as("the page has no such field").isTrue();
    }

    @Test
    void RISK005_aGapInThePeopleRowsIsNotAServerError() {
        StripesForm form = peopleForm();
        for (int row = 1; row <= 5; row++) {
            for (String field : List.of("", ".username", ".firstName", ".lastName", ".email")) {
                form.remove("people[" + row + "]" + field);
            }
        }
        Page saved = form.set(NEW + ".username", "aftergap").set(NEW + ".firstName", "After").set(NEW + ".lastName", "Gap")
                .set(NEW + ".password", "secret1").submit("Save");

        assertThat(saved.status()).as("was 500: rows 1 to 5 were empty slots").isEqualTo(302);
        assertThat(usernames()).containsExactly("scooby", "shaggy", "scrappy", "daphne", "velma", "fred", "aftergap");
    }

    @Test
    void BUG009_aNewPersonNeedsAPassword() {
        Page back = web.follow(peopleForm().set(NEW + ".username", "nopass").set(NEW + ".firstName", "No")
                .set(NEW + ".lastName", "Pass").submit("Save"));

        assertThat(back.status()).isEqualTo(200);
        assertThat(back.doc().select("form[action$=AdministerPeople.action] ol > li").eachText())
                .containsExactly("People Password is a required field");
        assertThat(usernames()).doesNotContain("nopass");
    }

    @Test
    void BUG009_aPersonAddedWithAPasswordCanLogIn() {
        Page admin = web.get(ADMIN);
        assertThat(admin.doc().select("input[type=password][name=\"" + NEW + ".password\"]"))
                .as("the blank row asks for a password").hasSize(1);

        Page saved = admin.formFor("AdministerPeople.action").set(NEW + ".username", "adminmade").set(NEW + ".firstName", "Admin")
                .set(NEW + ".lastName", "Made").set(NEW + ".password", "secret1").submit("Save");
        assertThat(saved.status()).isEqualTo(302);

        web = new WebClient(web.resolve(""));
        Page in = loginAs("adminmade", "secret1");
        assertThat(in.status()).isEqualTo(302);
        assertThat(in.header("Location")).hasValueSatisfying(l -> assertThat(l).endsWith("/bugzooky/BugList.action"));
    }

    @Test
    void BUG009_loggingInAsSomeoneWithNoPasswordIsAWrongPasswordNotAServerError() {
        people.save(new Person("nopass", null, "No", "Pass", null));
        web = new WebClient(web.resolve(""));

        Page refused = loginAs("nopass", "anything");

        assertThat(refused.status()).as("was 500: a NullPointerException in the login").isEqualTo(200);
        assertThat(refused.doc().select("ol > li").eachText()).containsExactly("The Password entered does not match the Password on file.");
    }

    @Test
    void BUG045_aNewRowKeptByAFailedSaveCanBeSavedOnceCorrected() {
        Page back = web.follow(peopleForm().set(NEW + ".username", "newp").set(NEW + ".firstName", "New")
                .set(NEW + ".password", "secret1").submit("Save"));
        assertThat(back.doc().select("input[type=hidden][name=\"people[6]\"]").eachAttr("value")).as("was \"null\"").containsExactly("");

        Page saved = back.formFor("AdministerPeople.action").set(NEW + ".lastName", "Person").set(NEW + ".password", "secret1")
                .submit("Save");

        assertThat(saved.status()).as("was 200: The number null is not a valid Person ID").isEqualTo(302);
        assertThat(usernames()).contains("newp");
    }
}
