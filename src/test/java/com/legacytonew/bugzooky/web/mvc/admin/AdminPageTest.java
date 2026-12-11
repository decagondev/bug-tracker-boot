package com.legacytonew.bugzooky.web.mvc.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import net.sourceforge.stripes.util.CryptoUtil;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The admin page on Spring MVC (W3.S9): what it shows, each expectation taken from
 * {@code AdministerBugzooky.jsp} on the W3.S8 build and {@code baseline/wave-0}.
 */
class AdminPageTest extends BugzookyWebTest {

    private static final String ADMIN = AdministerController.COMPONENTS;

    @Autowired
    ComponentService components;

    @Autowired
    PersonService people;

    @BeforeEach
    void login() {
        loginAs("scooby", "scooby");
    }

    private static Element form(Document doc, String action) {
        return doc.selectFirst("form[action=/examples/bugzooky/" + action + "]");
    }

    @Test
    void theHeadersLinkOpensThePageWithBothForms() {
        Page page = web.get(ADMIN);

        assertThat(page.status()).isEqualTo(200);
        assertThat(page.doc().title()).isEqualTo("Bugzooky - Administer Bugzooky");
        assertThat(page.doc().select(".subtitle").eachText()).containsExactly("People", "Components");
        assertThat(page.doc().select("form").eachAttr("action"))
                .containsExactly("/examples/bugzooky/AdministerPeople.action", "/examples/bugzooky/AdministerComponents.action");
        assertThat(page.doc().select("form").eachAttr("method")).containsOnly("post");
    }

    @Test
    void thePeopleAddressShowsTheSamePage() {
        Document viaPeople = web.get(AdministerController.PEOPLE).doc();
        Document viaComponents = web.get(ADMIN).doc();

        assertThat(viaPeople.select("#pageContent").outerHtml().replaceAll("value=\"[^\"]{40,}\"", ""))
                .isEqualTo(viaComponents.select("#pageContent").outerHtml().replaceAll("value=\"[^\"]{40,}\"", ""));
    }

    @Test
    void thePeopleFormListsEveryoneWithABlankRowLast() {
        Element people = form(web.get(ADMIN).doc(), "AdministerPeople.action");

        assertThat(people.select("th").stream().map(Element::text).toList()).containsExactly("", "ID", "Username", "First Name", "Last Name", "Email");
        assertThat(people.select("input[name=deleteIds]").eachAttr("value")).containsExactly("0", "1", "2", "3", "4", "5");
        assertThat(people.select("input[type=hidden][name^=people]").eachAttr("value")).containsExactly("0", "1", "2", "3", "4", "5");
        assertThat(people.select("input[name=people[5].username]").val()).isEqualTo("fred");
        assertThat(people.select("input[name=people[3].email]").val()).isEqualTo("daphne@mystery.machine.tv");
        assertThat(people.select("input[name^=people[6]]").eachAttr("name"))
                .containsExactly("people[6].username", "people[6].firstName", "people[6].lastName", "people[6].email");
        assertThat(people.select("input[name^=people[6]]")).allSatisfy(i -> assertThat(i.hasAttr("value")).isFalse());
        assertThat(people.select("input[type=submit]").outerHtml()).isEqualTo("<input name=\"Save\" type=\"submit\" value=\"Save Changes\">");
    }

    @Test
    void theFieldsCarryTheLegacyMaximumLengths() {
        Element people = form(web.get(ADMIN).doc(), "AdministerPeople.action");
        Element comps = form(web.get(ADMIN).doc(), "AdministerComponents.action");

        assertThat(people.select("input[name=people[0].username]").attr("maxlength")).isEqualTo("15");
        assertThat(people.select("input[name=people[0].firstName]").attr("maxlength")).isEqualTo("25");
        assertThat(people.select("input[name=people[0].lastName]").attr("maxlength")).isEqualTo("25");
        assertThat(people.select("input[name=people[0].email]").hasAttr("maxlength")).isFalse();
        assertThat(comps.select("input[type=text]")).allSatisfy(i -> assertThat(i.attr("maxlength")).isEqualTo("25"));
    }

    @Test
    void theComponentsFormListsEveryComponentWithABlankRowLast() {
        Element comps = form(web.get(ADMIN).doc(), "AdministerComponents.action");

        assertThat(comps.select("table").attr("style")).isEqualTo("width: auto;");
        assertThat(comps.select("th").stream().map(Element::text).toList()).containsExactly("", "ID", "Component Name");
        assertThat(comps.select("tr:has(td)").stream().map(Element::text).toList()).containsExactly("0", "1", "2", "3", "4", "");
        assertThat(comps.select("input[type=text]").eachAttr("name")).containsExactly("components[0].name", "components[1].name",
                "components[2].name", "components[3].name", "components[4].name", "components[5].name");
        assertThat(comps.select("input[name=components[2].name]").val()).isEqualTo("Component 2");
        assertThat(comps.select("input[name=components[5].name]").hasAttr("value")).isFalse();
        assertThat(comps.select("input[name=deleteIds][checked]")).isEmpty();
        assertThat(comps.select("input[type=submit]").outerHtml()).isEqualTo("<input name=\"save\" type=\"submit\" value=\"Save Changes\">");
    }

    @Test
    void theDeleteBoxesAreTheJsps() {
        String body = web.get(ADMIN).body();

        assertThat(body).contains("<input onclick=\"handleCheckboxRangeSelection(this, event);\" name=\"deleteIds\" type=\"checkbox\" value=\"3\" />");
        assertThat(body).contains("<input name=\"components[3]\" type=\"hidden\" value=\"3\" />");
        assertThat(body).contains("<input maxlength=\"25\" name=\"components[3].name\" type=\"text\" value=\"Component 3\" />");
        assertThat(body).contains("<img src=\"/examples/bugzooky/trash.png\" title=\"Delete\" />");
    }

    @Test
    void bothFormsComeBackThroughTheJspWhileThePeopleFormIsStripes() {
        Document doc = web.get(ADMIN).doc();

        assertThat(doc.select("input[name=_sourcePage]").eachAttr("value")).hasSize(2)
                .allSatisfy(v -> assertThat(CryptoUtil.decrypt(v)).isEqualTo("/bugzooky/AdministerBugzooky.jsp"));
        assertThat(doc.select("input[name=__fp]").eachAttr("value"))
                .allSatisfy(v -> assertThat(CryptoUtil.decrypt(v)).as("the delete boxes, as Stripes combined them").isEqualTo("deleteIds||"));
    }

    @Test
    void theFooterStillLinksToTheJspThatShowsThePeopleFormsErrors() {
        Document doc = web.get(ADMIN).doc();

        assertThat(doc.select("#footer a:containsOwn(View this JSP)").attr("href"))
                .isEqualTo("/examples/bugzooky/view/bugzooky/AdministerBugzooky.jsp");
        assertThat(doc.select("#footer option").eachText()).contains("/bugzooky/AdministerBugzooky.jsp");
    }

    @Test
    void storedTextIsPrintedAsText() {
        Component c = components.find(1).orElseThrow();
        c.setName("<b>Bold</b> & co");
        components.saveAndDelete(List.of(c), null);
        Person p = people.find(2).orElseThrow();
        p.setFirstName("<i>Scrap</i>");

        Document doc = web.get(ADMIN).doc();

        assertThat(doc.select("input[name=components[1].name]").val()).isEqualTo("<b>Bold</b> & co");
        assertThat(doc.select("input[name=people[2].firstName]").val()).isEqualTo("<i>Scrap</i>");
        assertThat(doc.select("#pageContent b, #pageContent i")).isEmpty();
    }

    @Test
    void aPersonWithNoEmailHasAnEmailFieldWithNoValue() {
        Person p = people.find(4).orElseThrow();
        p.setEmail(null);

        Element email = web.get(ADMIN).doc().selectFirst("input[name=people[4].email]");

        assertThat(email.hasAttr("value")).as("as Stripes wrote a null").isFalse();
    }

    @Test
    void withNoComponentsTheBlankRowIsTheFirst() {
        components.saveAndDelete(List.of(), components.findAll().stream().mapToInt(Component::getId).toArray());

        Element comps = form(web.get(ADMIN).doc(), "AdministerComponents.action");

        assertThat(comps.select("input[type=text]").eachAttr("name")).as("DEV-027: was components[6]").containsExactly("components[0].name");
        assertThat(comps.select("input[name=deleteIds]")).isEmpty();
        assertThat(CryptoUtil.decrypt(comps.select("input[name=__fp]").val())).as("no boxes, no names").isEmpty();
    }

    @Test
    void theAddressIsNotRead() {
        Document doc = web.get(ADMIN + "?deleteIds=1&components%5B0%5D.name=Prefill&people%5B0%5D.username=pp").doc();

        assertThat(doc.select("input[name=deleteIds][checked]")).isEmpty();
        assertThat(doc.select("input[name=components[0].name]").val()).isEqualTo("Component 0");
        assertThat(doc.select("input[name=people[0].username]").val()).isEqualTo("scooby");
        assertThat(doc.select(".error")).isEmpty();
    }

    @Test
    void thePageNeedsALogin() {
        web.get("/bugzooky/Logout.action");

        Page page = web.get(ADMIN);

        assertThat(page.status()).isEqualTo(302);
        assertThat(page.location()).hasValueSatisfying(l -> assertThat(l).contains("/bugzooky/Login.action?targetUrl="));
    }

    @Test
    void anyLoggedInUserCanAdminister() {
        loginAs("fred", "fred");

        assertThat(web.get(ADMIN).status()).isEqualTo(200);
        assertThat(web.get(ADMIN).doc().select("#loginInfo").text()).isEqualTo("Welcome: Fred Jones | Logout");
    }

    @Test
    void theContentLanguageAndCharsetAreTheServers() {
        Page page = web.get(ADMIN);

        assertThat(page.header("Content-Language")).hasValue("en-GB");
        assertThat(page.header("Content-Type")).hasValue("text/html;charset=UTF-8");
    }

    @Test
    void aPeoplePostNamingNoButtonIsStripesAndShowsThePageUnchanged() {
        StripesForm form = web.get(ADMIN).formFor("AdministerPeople.action").set("people[0].firstName", "Changed");

        Page shown = form.submitWithoutButton();

        assertThat(shown.status()).isEqualTo(200);
        assertThat(shown.doc().select("#footer a:containsOwn(View this JSP)")).isNotEmpty();
        assertThat(shown.doc().select("input[name=people[0].firstName]").val()).isEqualTo("Scooby");
        assertThat(people.find(0).orElseThrow().getFirstName()).isEqualTo("Scooby");
    }

    @Test
    void aFailedPeoplePostStillBindsComponentsUntilW3S10() {
        // The rest of BUG-043: the JSP that shows the people form's errors binds the request into the
        // components form's bean. W3.S10 replaces the JSP; this test then turns round.
        Page jsp = web.follow(web.get(ADMIN).formFor("AdministerPeople.action").set("people[6].username", "ab")
                .add("components[1].name", "x").submit("Save"));

        assertThat(jsp.status()).isEqualTo(200);
        assertThat(components.find(1).orElseThrow().getName()).as("renamed, unvalidated").isEqualTo("x");
    }

    @Test
    void otherMethodsAreNotAllowed() {
        assertThat(web.send("PUT", ADMIN).status()).isEqualTo(405);
        assertThat(web.send("DELETE", AdministerController.PEOPLE).status()).isEqualTo(405);
    }
}
