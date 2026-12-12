package com.legacytonew.bugzooky.web.mvc.register;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import com.legacytonew.bugzooky.support.WebClient;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Registration on Spring MVC (W3.S13) against what the Stripes wizard did, probed on {@code baseline/wave-0}:
 * the checks and their messages, which values come back and where the focus goes, step one's values kept
 * for step two in the session (DEV-031), the thanks on the bug list, and crafted requests refused (DEV-010).
 */
class RegisterPageTest extends BugzookyWebTest {

    private static final String REGISTER = "/bugzooky/Register.action";
    private static final String FOCUS = "setTimeout(function(){try{var z=document.getElementById('%s');z.focus();z.select();}catch(e){}},1);";

    @Autowired
    PersonService people;

    private StripesForm stepOneForm() {
        return web.get(REGISTER).formFor("Register.action");
    }

    private Page stepOne(String first, String last, String username) {
        return stepOneForm().set("user.firstName", first).set("user.lastName", last).set("user.username", username)
                .submit("gotoStep2");
    }

    private static Page stepTwo(Page stepTwo, String password, String confirm) {
        return stepTwo.formFor("Register.action").set("user.password", password).set("confirmPassword", confirm)
                .submit("register");
    }

    private static Element input(Page page, String name) {
        return page.doc().selectFirst("form input[name=" + name + "]");
    }

    /** The input's attributes, in order, with the focus id shown as ID. */
    private static String attributes(Page page, String name) {
        Element input = input(page, name);
        return input.attributes().asList().stream()
                .map(a -> a.getKey() + "=" + (a.getKey().equals("id") ? "ID" : a.getValue())).toList().toString();
    }

    private static List<String> besideFields(Page page) {
        return page.doc().select("form td > span").eachText();
    }

    private static List<String> listed(Page page) {
        return page.doc().select("form ol > li").eachText();
    }

    private static List<String> flagged(Page page) {
        return page.doc().select("form input.error").eachAttr("name");
    }

    private static List<String> flaggedLabels(Page page) {
        return page.doc().select("form label.error").eachAttr("for");
    }

    /** The field the focus script selects. */
    private static String focused(Page page) {
        Element focus = page.doc().selectFirst("form input[id]");
        assertThat(focus.nextElementSibling().data()).isEqualTo(String.format(FOCUS, focus.id()));
        assertThat(page.doc().select("form script")).hasSize(1);
        return focus.attr("name");
    }

    // Step one

    @Test
    void stepOneIsStripesFormWithItsFocusScript() {
        Page page = web.get(REGISTER);

        assertThat(page.status()).isEqualTo(200);
        assertThat(page.doc().title()).isEqualTo("Bugzooky - Register");
        assertThat(attributes(page, "user.firstName")).isEqualTo("[maxlength=50, name=user.firstName, id=ID, type=text]");
        assertThat(attributes(page, "user.lastName")).isEqualTo("[maxlength=50, name=user.lastName, type=text]");
        assertThat(attributes(page, "user.username")).isEqualTo("[maxlength=20, name=user.username, type=text]");
        assertThat(input(page, "user.firstName").id()).matches("stripes--?\\d+");
        assertThat(focused(page)).isEqualTo("user.firstName");
        assertThat(page.doc().select("form label").eachText()).containsExactly("First Name", "Last Name", "Username");
        assertThat(page.doc().select("form label").eachAttr("for")).containsExactly("user.firstName", "user.lastName", "user.username");
        assertThat(page.doc().select("form p").eachText()).containsExactly("Please provide the following information:");
        assertThat(input(page, "gotoStep2").outerHtml()).isEqualTo("<input name=\"gotoStep2\" type=\"submit\" value=\"Next\">");
        assertThat(page.doc().select("form input[name=_sourcePage], form input[name=__fp]")).hasSize(2);
        assertThat(page.doc().select("form").attr("action")).startsWith("/examples/bugzooky/Register.action");
        assertThat(besideFields(page)).isEmpty();
        assertThat(flagged(page)).isEmpty();
        assertThat(page.header("Set-Cookie")).as("the page starts a session, as the JSP did").isPresent();
    }

    @Test
    void eachPageHasANewFocusId() {
        assertThat(input(web.get(REGISTER), "user.firstName").id()).isNotEqualTo(input(web.get(REGISTER), "user.firstName").id());
        assertThat(input(stepOne("Al", "B", "focusone"), "user.password").id())
                .isNotEqualTo(input(stepOne("Al", "B", "focustwo"), "user.password").id());
    }

    @Test
    void stepOneNeedsEveryFieldBesideItsBox() {
        Page page = stepOne("", "", "");

        assertThat(page.status()).isEqualTo(200);
        assertThat(besideFields(page)).containsExactly("First Name is a required field", "Last Name is a required field",
                "Username is a required field");
        assertThat(page.doc().select("form td > span").eachAttr("style")).containsOnly("color: #b72222;");
        assertThat(page.doc().select("form td > span + br")).hasSize(3);
        assertThat(flagged(page)).containsExactly("user.firstName", "user.lastName", "user.username");
        assertThat(flaggedLabels(page)).containsExactly("user.firstName", "user.lastName", "user.username");
        assertThat(attributes(page, "user.lastName")).isEqualTo("[maxlength=50, name=user.lastName, type=text, class=error, value=]");
        assertThat(focused(page)).isEqualTo("user.firstName");
        assertThat(listed(page)).isEmpty();
    }

    @Test
    void stepOneChecksLengthsOnTheTrimmedValues() {
        String fiftyOne = "a".repeat(51);
        Page tooLong = stepOne(fiftyOne, fiftyOne, "u".repeat(21));
        assertThat(besideFields(tooLong)).containsExactly("First Name must be no more than 50 characters long",
                "Last Name must be no more than 50 characters long", "Username must be no more than 20 characters long");

        Page tooShort = stepOne("Al", "B", "  abcd  ");
        assertThat(besideFields(tooShort)).containsExactly("Username must be at least 5 characters long");
        assertThat(flagged(tooShort)).containsExactly("user.username");
        assertThat(focused(tooShort)).isEqualTo("user.username");

        Page justRight = stepOne(" " + "a".repeat(50) + " ", "b".repeat(50), " " + "u".repeat(20) + " ");
        assertThat(justRight.doc().select("form p").first().text()).startsWith("Welcome aaaa");
        assertThat(stepOne("Al", "B", "abcde").doc().select("input[name=user.password]")).hasSize(1);
    }

    @Test
    void afterAnErrorAFieldShowsItsTrimmedValueOrAsSentWhenInError() {
        Page page = stepOne("  <b>Al  ", "   ", "  abc  ");

        assertThat(input(page, "user.firstName").attr("value")).isEqualTo("<b>Al");
        assertThat(input(page, "user.lastName").attr("value")).isEqualTo("   ");
        assertThat(input(page, "user.username").attr("value")).isEqualTo("  abc  ");
        assertThat(page.body()).doesNotContain("<b>Al");
        assertThat(focused(page)).isEqualTo("user.lastName");
    }

    @Test
    void aFieldThePostDidntSendHasNoValueAttribute() {
        Page page = stepOneForm().set("user.firstName", "Al").remove("user.lastName").remove("user.username").submit("gotoStep2");

        assertThat(besideFields(page)).containsExactly("Last Name is a required field", "Username is a required field");
        assertThat(attributes(page, "user.lastName")).isEqualTo("[maxlength=50, name=user.lastName, id=ID, type=text, class=error]");
        assertThat(attributes(page, "user.username")).isEqualTo("[maxlength=20, name=user.username, type=text, class=error]");
        assertThat(input(page, "user.firstName").attr("value")).isEqualTo("Al");
    }

    @Test
    void aTakenUsernameIsNamedAsTypedIgnoringCase() {
        Page page = stepOne("Al", "B", " SCOOBY ");

        assertThat(besideFields(page)).containsExactly("The Username ' SCOOBY ' is already taken.");
        assertThat(flagged(page)).containsExactly("user.username");
        assertThat(flaggedLabels(page)).containsExactly("user.username");
        assertThat(focused(page)).isEqualTo("user.username");
        assertThat(input(page, "user.username").attr("value")).isEqualTo(" SCOOBY ");
        assertThat(input(page, "user.firstName").attr("value")).isEqualTo("Al");
    }

    @Test
    void aTakenUsernameIsEscapedInItsMessage() {
        people.save(new Person("<b>x'y", "secret", "Bold", "Name", "b@x.tv"));
        Page page = stepOne("Al", "B", "<b>x'y");

        assertThat(besideFields(page)).containsExactly("The Username '<b>x'y' is already taken.");
        assertThat(page.doc().select("form td > span b")).isEmpty();
    }

    @Test
    void theUsernameIsCheckedOnlyOnceEveryFieldPasses() {
        assertThat(besideFields(stepOne("", "B", "scooby"))).containsExactly("First Name is a required field");
    }

    @Test
    void aFieldSentTwiceTakesItsFirstValue() {
        Page page = stepOneForm().set("user.firstName", "First").add("user.firstName", "Second").set("user.lastName", "B")
                .set("user.username", "twice").submit("gotoStep2");

        assertThat(page.doc().select("form p").first().text()).isEqualTo("Welcome First, please pick a password:");
    }

    // Step two

    @Test
    void stepTwoWelcomesByFirstNameAndAsksForThePassword() {
        Page page = stepOne("  New  ", "Bie", "newbie");

        assertThat(page.status()).isEqualTo(200);
        assertThat(page.doc().title()).isEqualTo("Bugzooky - Register");
        assertThat(page.doc().select("form p").eachText()).containsExactly("Welcome New, please pick a password:");
        assertThat(attributes(page, "user.password")).isEqualTo("[maxlength=20, name=user.password, id=ID, type=password]");
        assertThat(attributes(page, "confirmPassword")).isEqualTo("[maxlength=20, name=confirmPassword, type=password]");
        assertThat(focused(page)).isEqualTo("user.password");
        assertThat(page.doc().select("form label").eachText()).containsExactly("Password", "Confirm Password");
        assertThat(input(page, "register").outerHtml()).isEqualTo("<input name=\"register\" type=\"submit\" value=\"Create Account\">");
        assertThat(page.doc().select("form input[type=hidden]").eachAttr("name")).as("step one waits in the session (DEV-031)")
                .containsExactly("_csrf", "_sourcePage", "__fp");
        assertThat(listed(page)).isEmpty();
    }

    @Test
    void stepTwoListsTheConfirmationsErrorFirst() {
        Page blank = stepTwo(stepOne("New", "Bie", "newbie"), "", "");
        assertThat(page(blank)).isEqualTo("Please fix the following errors:");
        assertThat(listed(blank)).containsExactly("Confirm Password is a required field", "Password is a required field");
        assertThat(flagged(blank)).containsExactly("user.password", "confirmPassword");
        assertThat(flaggedLabels(blank)).containsExactly("user.password", "confirmPassword");
        assertThat(focused(blank)).isEqualTo("user.password");
        assertThat(blank.doc().select("form p").eachText()).containsExactly("Welcome New, please pick a password:");

        Page lengths = stepTwo(stepOne("New", "Bie", "newbie"), "abcd", "p".repeat(21));
        assertThat(listed(lengths)).containsExactly("Confirm Password must be no more than 20 characters long",
                "Password must be at least 5 characters long");
    }

    private static String page(Page page) {
        return page.doc().select("form > div").first().text();
    }

    @Test
    void passwordsThatDontMatchFlagTheConfirmation() {
        Page page = stepTwo(stepOne("New", "Bie", "newbie"), "secret1", "secret2");

        assertThat(listed(page)).containsExactly("The Passwords entered did not match.");
        assertThat(flagged(page)).containsExactly("confirmPassword");
        assertThat(flaggedLabels(page)).containsExactly("confirmPassword");
        assertThat(focused(page)).isEqualTo("confirmPassword");
        assertThat(input(page, "user.password").hasAttr("value")).as("never shown back").isFalse();
        assertThat(people.findByUsername("newbie")).isEmpty();
    }

    @Test
    void registeringLogsInAndThanksOnTheBugList() {
        Page done = stepTwo(stepOne(" New ", " Bie ", " newbie "), " secret1 ", "secret1");

        assertThat(done.status()).isEqualTo(302);
        assertThat(done.location()).hasValueSatisfying(l -> assertThat(l).matches(".*/examples/bugzooky/BugList.action\\?__fsk=-?\\d+"));
        Page list = web.follow(done);
        assertThat(list.doc().select("ul.messages > li").eachText())
                .containsExactly("Thank you for registering, New. Your account has been created with username 'newbie'.");
        assertThat(list.doc().select("#loginInfo").text()).isEqualTo("Welcome: New Bie | Logout");
        assertThat(web.get("/bugzooky/BugList.action").doc().select("ul.messages")).as("shown once").isEmpty();
        Person person = people.findByUsername("newbie").orElseThrow();
        assertThat(List.of(person.getFirstName(), person.getLastName(), person.getUsername()))
                .containsExactly("New", "Bie", "newbie");
        assertThat(people.passwordMatches(person, "secret1")).as("stored as a hash (RISK-001)").isTrue();
        assertThat(person.getEmail()).isNull();
        assertThat(new WebClient(web.resolve("")).get("/bugzooky/Login.action").formFor("Login.action")
                .set("username", "NEWBIE").set("password", "secret1").submit("login").status()).isEqualTo(302);
    }

    @Test
    void theThanksPrintsTheNamesAsText() {
        Page list = web.follow(stepTwo(stepOne("<i>New</i>", "Bie", "<b>newbie"), "secret1", "secret1"));

        assertThat(list.doc().select("ul.messages > li").eachText())
                .containsExactly("Thank you for registering, <i>New</i>. Your account has been created with username '<b>newbie'.");
        assertThat(list.doc().select("ul.messages i, ul.messages b")).isEmpty();
    }

    @Test
    void registeringWhileLoggedInSwitchesUser() {
        loginAsScooby();
        web.follow(stepTwo(stepOne("New", "Bie", "newbie"), "secret1", "secret1"));

        assertThat(web.get("/bugzooky/BugList.action").doc().select("#loginInfo").text()).isEqualTo("Welcome: New Bie | Logout");
    }

    @Test
    void BUG047_registeringGivesTheSessionANewId() {
        Page stepTwo = stepOne("New", "Bie", "newbie");

        assertThat(stepTwo(stepTwo, "secret1", "secret1").header("Set-Cookie"))
                .hasValueSatisfying(c -> assertThat(c).startsWith("JSESSIONID="));
    }

    @Test
    void aUsernameTakenBetweenTheStepsIsReportedOnStepTwo() {
        Page mine = stepOne("Mine", "One", "racer");
        WebClient other = new WebClient(web.resolve(""));
        Page theirs = other.get(REGISTER).formFor("Register.action").set("user.firstName", "Theirs").set("user.lastName", "Two")
                .set("user.username", "RACER").submit("gotoStep2");
        assertThat(stepTwo(theirs, "secret1", "secret1").status()).isEqualTo(302);

        Page both = stepTwo(mine, "secret1", "secret2");
        assertThat(listed(both)).containsExactly("The Passwords entered did not match.", "The Username 'racer' is already taken.");
        assertThat(flagged(both)).containsExactly("confirmPassword");
        Page taken = stepTwo(mine, "secret1", "secret1");
        assertThat(listed(taken)).containsExactly("The Username 'racer' is already taken.");
        assertThat(flagged(taken)).isEmpty();
        assertThat(focused(taken)).isEqualTo("user.password");
        assertThat(people.findByUsername("racer").orElseThrow().getFirstName()).isEqualTo("Theirs");
    }

    // Starting again, and requests no page sends

    @Test
    void stepTwoAfterTheSessionEndedStartsAgain() {
        Page stepTwo = stepOne("New", "Bie", "newbie");
        web.get("/bugzooky/Logout.action");

        Page again = stepTwo(stepTwo, "secret1", "secret1");
        assertThat(again.status()).isEqualTo(200);
        assertThat(again.doc().select("form p").eachText()).containsExactly("Please provide the following information:");
        assertThat(input(again, "user.firstName").hasAttr("value")).isFalse();
        assertThat(people.findByUsername("newbie")).isEmpty();
    }

    @Test
    void stepTwoStillWorksAfterTheFirstPageIsOpenedAgain() {
        Page stepTwo = stepOne("New", "Bie", "newbie");
        assertThat(web.get(REGISTER).status()).isEqualTo(200);

        assertThat(stepTwo(stepTwo, "secret1", "secret1").status()).isEqualTo(302);
        assertThat(people.findByUsername("newbie")).isPresent();
    }

    @Test
    void aLaterStepOneReplacesTheOneWaiting() {
        Page first = stepOne("First", "One", "firstone");
        stepOne("Second", "Two", "secondtwo");

        assertThat(stepTwo(first, "secret1", "secret1").status()).isEqualTo(302);
        assertThat(people.findByUsername("firstone")).as("DEV-031: one registration waits per session").isEmpty();
        assertThat(people.findByUsername("secondtwo")).isPresent();
    }

    @Test
    void registeringEndsTheWait() {
        Page stepTwo = stepOne("New", "Bie", "newbie");
        assertThat(stepTwo(stepTwo, "secret1", "secret1").status()).isEqualTo(302);

        // The login that registering does gives the browser a new CSRF token (DEV-005, W4.S5), so the old
        // step two is refused as not sent from a page; on the original it started registration again.
        Page again = stepTwo(stepTwo, "secret1", "secret1");
        assertThat(again.status()).isEqualTo(400);
        assertThat(again.doc().text()).contains(com.legacytonew.bugzooky.web.mvc.BadRequestPage.NOT_FROM_A_PAGE);
        assertThat(people.findAll()).filteredOn(p -> "newbie".equals(p.getUsername())).hasSize(1);
    }

    @Test
    void aPostNamingNoButtonShowsAnEmptyStepOne() {
        Page page = stepOneForm().set("user.firstName", "Al").set("user.lastName", "B").set("user.username", "nobutton")
                .submitWithoutButton();

        assertThat(page.status()).isEqualTo(200);
        assertThat(input(page, "user.firstName").hasAttr("value")).isFalse();
        assertThat(besideFields(page)).isEmpty();
    }

    @Test
    void anImageButtonOrANamedEventWorksToo() {
        Page image = stepOneForm().set("user.firstName", "Al").set("user.lastName", "B").set("user.username", "imagebutton")
                .add("gotoStep2.x", "3").add("gotoStep2.y", "4").submitWithoutButton();
        assertThat(image.doc().select("form p").first().text()).isEqualTo("Welcome Al, please pick a password:");

        Page named = stepOneForm().set("user.firstName", "Bo").set("user.lastName", "B").set("user.username", "namedevent")
                .add("_eventName", "gotoStep2").submitWithoutButton();
        assertThat(named.doc().select("form p").first().text()).isEqualTo("Welcome Bo, please pick a password:");
    }

    @Test
    void aPostNotFromAPageIsRefused() {
        Page page = stepOneForm().set("user.firstName", "a").set("user.lastName", "b").set("user.username", "notapage")
                .remove("_sourcePage").remove("__fp").submit("gotoStep2");
        Page start = web.post(REGISTER);

        assertThat(page.status()).isEqualTo(400);
        assertThat(start.status()).as("a bare post").isEqualTo(400);
        assertThat(web.get(REGISTER + "?start=").status()).as("a link to the start").isEqualTo(200);
        assertThat(web.get(REGISTER + "?_eventName=nope").status()).as("a button the page doesn't have").isEqualTo(400);
    }
}
