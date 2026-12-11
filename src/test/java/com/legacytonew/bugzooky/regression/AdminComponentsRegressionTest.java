package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The components half of the admin page (W3.S9). Each test failed on the Stripes page first, for the reason
 * its name gives; each defect was confirmed on {@code baseline/wave-0} with browser-shaped posts.
 */
class AdminComponentsRegressionTest extends BugzookyWebTest {

    private static final String ADMIN = "/bugzooky/AdministerComponents.action";
    private static final String PEOPLE = "/bugzooky/AdministerPeople.action";

    @Autowired
    ComponentService components;

    @Autowired
    PersonService people;

    @BeforeEach
    void login() {
        loginAs("scooby", "scooby");
    }

    private StripesForm componentsForm() {
        return web.get(ADMIN).formFor("AdministerComponents.action");
    }

    private static String newRow(Document admin) {
        return admin.select("form[action$=AdministerComponents.action] input[type=text]").last().attr("name");
    }

    private List<String> names() {
        return components.findAll().stream().map(Component::getName).toList();
    }

    private static List<String> ticked(Document doc, String form) {
        return doc.select("form[action$=" + form + "] input[name=deleteIds][checked]").eachAttr("value");
    }

    private void deleteEveryComponent() {
        components.saveAndDelete(List.of(), components.findAll().stream().mapToInt(Component::getId).toArray());
    }

    @Test
    void BUG041_withNoComponentsANewOneCanBeAdded() {
        deleteEveryComponent();
        Page admin = web.get(ADMIN);

        Page saved = admin.formFor("AdministerComponents.action").set(newRow(admin.doc()), "The only one").submit("save");

        assertThat(saved.status()).as("was 500: the new row was components[6], after the people").isEqualTo(302);
        assertThat(names()).containsExactly("The only one");
    }

    @Test
    void BUG041_savingAnEmptyListUntouchedIsNotAServerError() {
        deleteEveryComponent();

        Page saved = componentsForm().submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(components.findAll()).isEmpty();
    }

    @Test
    void BUG042_aFailedComponentSaveTicksNoPeople() {
        Page back = componentsForm().set("components[0].name", "ab").add("deleteIds", "1").add("deleteIds", "4").submit("save");

        assertThat(back.status()).isEqualTo(200);
        assertThat(ticked(back.doc(), "AdministerComponents.action")).containsExactly("1", "4");
        assertThat(ticked(back.doc(), "AdministerPeople.action")).as("shaggy and velma, one click from deletion").isEmpty();
    }

    @Test
    void BUG042_aBadDeleteIdIsNotAnErrorOfThePeopleForm() {
        Page back = componentsForm().add("deleteIds", "abc").submit("save");

        Document doc = back.doc();
        assertThat(doc.select("form[action$=AdministerComponents.action] ol > li").eachText())
                .containsExactly("The value (abc) entered in field Delete Ids must be a valid number");
        assertThat(doc.select("form[action$=AdministerPeople.action] ol > li")).isEmpty();
        assertThat(doc.select("form[action$=AdministerPeople.action] .error")).isEmpty();
    }

    @Test
    void BUG043_aLinkToTheAdminPageCantRenameAPerson() {
        web.get(ADMIN + "?people%5B0%5D.username=pp&people%5B1%5D.firstName=x");

        Person scooby = people.find(0).orElseThrow();
        assertThat(scooby.getUsername()).as("scooby could no longer log in").isEqualTo("scooby");
        assertThat(people.find(1).orElseThrow().getFirstName()).isEqualTo("Shaggy");
    }

    @Test
    void BUG043_aLinkToThePeopleAddressCantRenameAComponent() {
        web.get(PEOPLE + "?components%5B1%5D.name=x");

        assertThat(components.find(1).orElseThrow().getName()).isEqualTo("Component 1");
    }

    @Test
    void BUG023_aRejectedSaveRenamesNoComponent() {
        Page back = componentsForm().set("components[0].name", "ab").set("components[1].name", "Renamed One").submit("save");

        assertThat(back.status()).isEqualTo(200);
        assertThat(names()).containsExactly("Component 0", "Component 1", "Component 2", "Component 3", "Component 4");
    }

    @Test
    void BUG035_aLinkCantRenameOrDeleteComponents() {
        web.get(ADMIN + "?save=&deleteIds=4&components%5B0%5D=0&components%5B0%5D.name=SavedByLink");

        assertThat(names()).containsExactly("Component 0", "Component 1", "Component 2", "Component 3", "Component 4");
    }

    @Test
    void BUG038_aSaveCanChangeOnlyAComponentsName() {
        componentsForm().set("components[2].name", "Crafted").add("components[2].id", "77").submit("save");

        assertThat(components.find(77)).isEmpty();
        assertThat(components.find(2).orElseThrow().getName()).isEqualTo("Crafted");
        assertThat(components.findAll()).hasSize(5);
    }

    @Test
    void RISK005_aGapInTheRowNumbersIsNotAServerError() {
        Page saved = componentsForm().add("components[9].name", "After a gap").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(names()).contains("After a gap");
    }

    @Test
    void RISK005_aPostNamingBothButtonsIsRefusedNotAServerError() {
        Page refused = componentsForm().set("components[0].name", "Both").add("view", "").submit("save");

        assertThat(refused.status()).isEqualTo(400);
        assertThat(components.find(0).orElseThrow().getName()).isEqualTo("Component 0");
    }
}
