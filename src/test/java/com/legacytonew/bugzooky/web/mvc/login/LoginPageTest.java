package com.legacytonew.bugzooky.web.mvc.login;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.StripesForm;
import com.legacytonew.bugzooky.support.WebClient;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The login and logout pages on Spring MVC (W3.S11), against what the Stripes pages did: each expectation was
 * probed on the W3.S10 build and on {@code baseline/wave-0} first (the baseline shows no login errors, BUG-008).
 */
class LoginPageTest extends BugzookyWebTest {

    private static final String LOGIN = LoginController.LOGIN;
    private static final String NOBODY = "The Username 'nobody' does not exist. Please check your Username and try again.";
    private static final String WRONG = "The Password entered does not match the Password on file.";

    @Autowired
    PersonService people;

    private StripesForm form() {
        return web.get(LOGIN).formFor("Login.action");
    }

    private StripesForm filled(String username, String password) {
        return form().set("username", username).set("password", password);
    }

    private static List<String> errors(Page page) {
        return page.doc().select("ol > li").eachText();
    }

    private static Element field(Page page, String name) {
        return page.doc().selectFirst("form input[name=" + name + "]");
    }

    private boolean loggedIn() {
        return web.get("/bugzooky/BugList.action").status() == 200;
    }

    @Test
    void theLoginPageIsStripesFormWithItsFocusScriptAndWelcome() {
        Page page = web.get(LOGIN);

        assertThat(page.status()).isEqualTo(200);
        assertThat(page.doc().title()).isEqualTo("Bugzooky - Login");
        Element form = page.doc().selectFirst("form");
        assertThat(form.attr("method")).isEqualTo("post");
        assertThat(form.attr("action")).startsWith("/examples/bugzooky/Login.action");
        Element username = field(page, "username");
        assertThat(username.attributes().asList()).extracting(a -> a.getKey()).containsExactly("name", "id", "type");
        assertThat(username.id()).matches("stripes--?\\d+");
        assertThat(username.nextElementSibling().data()).isEqualTo("setTimeout(function(){try{var z=document.getElementById('"
                + username.id() + "');z.focus();z.select();}catch(e){}},1);");
        assertThat(field(page, "password").attributes().asList()).extracting(a -> a.getKey()).containsExactly("name", "type");
        assertThat(field(page, "targetUrl").outerHtml()).isEqualTo("<input name=\"targetUrl\" type=\"hidden\" value=\"\">");
        assertThat(field(page, "login").outerHtml()).isEqualTo("<input name=\"login\" type=\"submit\" value=\"Login\">");
        assertThat(form.select("label").eachAttr("for")).containsExactly("username", "password");
        assertThat(form.select("input[name=_sourcePage], input[name=__fp]")).hasSize(2);
        assertThat(page.doc().select(".sectionTitle").eachText()).containsExactly("Login", "Welcome", "Intuitive development");
        assertThat(page.doc().select("a:contains(register)").attr("href")).startsWith("/examples/bugzooky/Register.action");
        assertThat(page.doc().select("#loginInfo").text()).isEmpty();
        assertThat(page.body()).doesNotContain("View this JSP").doesNotContain("Login.jsp").doesNotContain("Exit.jsp");
        assertThat(page.header("Set-Cookie")).as("the page starts a session, as the JSP did").isPresent();
    }

    @Test
    void onAFirstVisitTheAddressesCarryTheNewSession() {
        Page first = web.get(LOGIN);

        assertThat(first.doc().selectFirst("form").attr("action")).matches("/examples/bugzooky/Login.action;jsessionid=[0-9A-F]+");
        assertThat(first.doc().select("a:contains(register)").attr("href")).matches("/examples/bugzooky/Register.action;jsessionid=[0-9A-F]+");
    }

    @Test
    void eachPageGetsANewFocusId() {
        assertThat(field(web.get(LOGIN), "username").id()).isNotEqualTo(field(web.get(LOGIN), "username").id());
    }

    @Test
    void loggedInThePageOffersTheUsersNameAndSaysWhoIsLoggedIn() {
        loginAsScooby();
        Page page = web.get(LOGIN);

        assertThat(field(page, "username").val()).isEqualTo("scooby");
        assertThat(page.doc().select("#loginInfo").text()).isEqualTo("Welcome: Scooby Doo | Logout");
        assertThat(page.doc().select("td p").eachText()).containsExactly("You are already logged in as 'scooby'. Logging in"
                + " again will cause you to be logged out, and then re-logged in with the username and password supplied.");
        assertThat(page.doc().select(".sectionTitle").eachText()).containsExactly("Login");
    }

    @Test
    void blankFieldsAreRequiredPasswordFirstAndShownAsTyped() {
        Page blank = filled("", "").submit("login");
        Page spaces = filled("   ", "  ").submit("login");
        Page onlyUser = form().set("username", "scooby").remove("password").submit("login");

        assertThat(blank.status()).isEqualTo(200);
        assertThat(errors(blank)).containsExactly("Password is a required field", "Username is a required field");
        assertThat(field(blank, "username").outerHtml()).contains("value=\"\"");
        assertThat(errors(spaces)).containsExactly("Password is a required field", "Username is a required field");
        assertThat(field(spaces, "username").val()).isEqualTo("   ");
        assertThat(errors(onlyUser)).containsExactly("Password is a required field");
        assertThat(blank.doc().selectFirst("ol").previousElementSibling().text()).isEqualTo("Please fix the following errors:");
        assertThat(loggedIn()).isFalse();
    }

    @Test
    void anUnknownUserIsNamedAsTypedAndEscaped() {
        Page spaced = filled(" nobody ", "x").submit("login");
        Page markup = filled("<b>x\"&", "x").submit("login");

        assertThat(errors(spaced)).containsExactly("The Username ' nobody ' does not exist. Please check your Username and try again.");
        assertThat(field(spaced, "username").val()).isEqualTo(" nobody ");
        assertThat(errors(markup)).containsExactly("The Username '<b>x\"&' does not exist. Please check your Username and try again.");
        assertThat(markup.body()).contains("&lt;b&gt;x&quot;&amp;").doesNotContain("<b>x");
    }

    @Test
    void aWrongPasswordKeepsTheNameAndTargetAsTypedAndNeverShowsThePassword() {
        Page page = filled(" scooby ", "wrong").set("targetUrl", " /x ").submit("login");

        assertThat(errors(page)).containsExactly(WRONG);
        assertThat(field(page, "username").val()).isEqualTo(" scooby ");
        assertThat(field(page, "targetUrl").val()).isEqualTo(" /x ");
        assertThat(field(page, "password").hasAttr("value")).isFalse();
        assertThat(loggedIn()).isFalse();
    }

    @Test
    void aLoginGoesToTheBugListAndLogsIn() {
        Page in = filled("scooby", "scooby").submit("login");

        assertThat(in.status()).isEqualTo(302);
        assertThat(in.location()).hasValue(web.resolve("/bugzooky/BugList.action").toString());
        assertThat(loggedIn()).isTrue();
    }

    @Test
    void theUsernameIsTrimmedAndAnyCaseAndThePasswordTrimmed() {
        assertThat(filled(" SCOOBY ", " scooby ").submit("login").status()).isEqualTo(302);
        assertThat(web.get("/bugzooky/BugList.action").doc().select("#loginInfo").text()).startsWith("Welcome: Scooby Doo");
    }

    @Test
    void aLoginGoesWhereTheUserWasGoingTrimmedAndAsWritten() {
        Page in = filled("scooby", "scooby").set("targetUrl", " /bugzooky/SingleBug.action?bug=1&x=%C3%A9 ").submit("login");

        assertThat(in.location()).hasValue(web.resolve("/bugzooky/SingleBug.action?bug=1&x=%C3%A9").toString());
    }

    /** DEV-004 (W4.S5): the original put the context path in front of anything, making broken addresses. */
    @Test
    void aTargetThatIsntAPathInThisAppGoesToTheBugList() {
        String list = web.resolve("/bugzooky/BugList.action").toString();
        for (String target : List.of("http://evil.example/x", "//evil.example/x", "/\\evil.example/x", "BugList.action",
                "/bugzooky/x\r\nSet-Cookie: a=b")) {
            WebClient browser = new WebClient(web.resolve(""));
            Page in = browser.get("/bugzooky/Login.action").formFor("Login.action").set("username", "scooby")
                    .set("password", "scooby").set("targetUrl", target).submit("login");
            assertThat(in.location()).as(target).hasValue(list);
        }
    }

    @Test
    void theWholeTripFromAPageThatNeedsALoginGoesBackToIt() {
        Page sent = web.get("/bugzooky/SingleBug.action?bug=2");
        Page login = web.follow(sent);

        assertThat(field(login, "targetUrl").val()).isEqualTo("/bugzooky/SingleBug.action?bug=2");
        Page in = login.formFor("Login.action").set("username", "fred").set("password", "fred").submit("login");
        assertThat(in.location()).hasValueSatisfying(l -> assertThat(l).endsWith("/bugzooky/SingleBug.action?bug=2"));
        assertThat(web.follow(in).status()).isEqualTo(200);
    }

    @Test
    void aFieldSentTwiceTakesItsFirstValue() {
        Page page = form().set("username", "nobody").add("username", "scooby").set("password", "x").submit("login");

        assertThat(errors(page)).containsExactly(NOBODY);
    }

    @Test
    void aPostNamingNoButtonShowsThePageWithWhatWasTyped() {
        Page page = filled("scooby", "scooby").submitWithoutButton();

        assertThat(page.status()).isEqualTo(200);
        assertThat(errors(page)).isEmpty();
        assertThat(field(page, "username").val()).isEqualTo("scooby");
        assertThat(loggedIn()).isFalse();
    }

    @Test
    void theEventCanBeAnImageButtonOrNamedAndOthersAreRefused() {
        assertThat(filled("scooby", "scooby").remove("login").add("login.x", "3").submitWithoutButton().status()).isEqualTo(302);
        web.get(LoginController.LOGOUT);
        assertThat(filled("scooby", "scooby").add("_eventName", "login").submitWithoutButton().status()).isEqualTo(302);
        web.get(LoginController.LOGOUT);
        assertThat(filled("scooby", "scooby").add("_eventName", "logout").submitWithoutButton().status()).isEqualTo(400);
        assertThat(filled("scooby", "scooby").add("view", "").submit("login").status()).isEqualTo(400);
        assertThat(loggedIn()).isFalse();
    }

    @Test
    void aPostNoPageCouldSendIsRefused() {
        Page page = web.post(LOGIN + "?login=&username=scooby&password=scooby");

        assertThat(page.status()).isEqualTo(400);
        assertThat(loggedIn()).isFalse();
    }

    @Test
    void BUG046_aLinkShowsTheLoginPageAndLogsNoOneIn() {
        Page page = web.get(LOGIN + "?login=&username=scooby&password=scooby");

        assertThat(page.status()).isEqualTo(200);
        assertThat(page.doc().select("input[name=username]").attr("value")).isEqualTo("scooby");
        assertThat(page.doc().select("input[name=password]").attr("value")).isEmpty();
        assertThat(errors(page)).isEmpty();
        assertThat(loggedIn()).isFalse();
    }

    @Test
    void BUG047_loggingInGivesTheSessionANewId() {
        StripesForm form = filled("scooby", "scooby");

        assertThat(form.submit("login").header("Set-Cookie")).hasValueSatisfying(c -> assertThat(c).startsWith("JSESSIONID="));
        assertThat(loggedIn()).isTrue();
    }

    @Test
    void theLoggedInUsersNameIsShownAsText() {
        people.save(new Person("<b>x", "secret", "Bold", "Name", "b@x.tv"));
        assertThat(filled("<b>x", "secret").submit("login").status()).isEqualTo(302);

        Page page = web.get(LOGIN);
        assertThat(page.doc().select("td p").eachText()).anyMatch(t -> t.startsWith("You are already logged in as '<b>x'."));
        assertThat(page.body()).doesNotContain("as '<b>x'");
    }

    @Test
    void loggingInAgainSwitchesUserAndAFailedLoginKeepsTheUser() {
        loginAsScooby();
        filled("fred", "wrong").submit("login");
        assertThat(web.get("/bugzooky/BugList.action").doc().select("#loginInfo").text()).startsWith("Welcome: Scooby Doo");

        filled("fred", "fred").submit("login");
        assertThat(web.get("/bugzooky/BugList.action").doc().select("#loginInfo").text()).startsWith("Welcome: Fred Jones");
    }

    @Test
    void logoutEndsTheSessionAndShowsTheExitPage() {
        loginAsScooby();
        Page out = web.get(LoginController.LOGOUT + "?anything=1");

        assertThat(out.status()).isEqualTo(200);
        assertThat(out.doc().title()).isEqualTo("Bugzooky - Thank You For Using Bugzooky");
        assertThat(out.doc().select("#loginInfo").text()).isEmpty();
        assertThat(out.doc().select("#pageContent a").eachAttr("href"))
                .containsExactly("http://www.stripesframework.org", "https://github.com/StripesFramework/stripes/releases");
        assertThat(out.header("Set-Cookie")).as("a new session, as the JSP started").isPresent();
        assertThat(out.body()).doesNotContain("View this JSP");
        assertThat(loggedIn()).isFalse();
    }

    @Test
    void logoutWorksLoggedOutTooButNotFromAPostNoPageSent() {
        assertThat(web.get(LoginController.LOGOUT).doc().title()).isEqualTo("Bugzooky - Thank You For Using Bugzooky");
        loginAsScooby();
        assertThat(web.post(LoginController.LOGOUT).status()).isEqualTo(400);
        assertThat(loggedIn()).isTrue();
    }

    @Test
    void theEntryPageIsTheLoginPage() {
        Page entry = web.get("/bugzooky/index.jsp");

        assertThat(entry.doc().title()).isEqualTo("Bugzooky - Login");
        assertThat(entry.doc().selectFirst("form").attr("action")).startsWith("/examples/bugzooky/Login.action");
    }
}
