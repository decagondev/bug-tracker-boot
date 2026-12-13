package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.WebClient;
import com.legacytonew.bugzooky.web.mvc.BadRequestPage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** W4.S5: Spring Security keeps passwords as BCrypt hashes (RISK-001) and wants a CSRF token on every form (DEV-005). */
class SecurityRegressionTest extends BugzookyWebTest {

    private static final String ADMIN = "/admin/components";

    @Autowired
    private PersonService people;

    @Test
    void RISK001_storedPasswordsAreBCryptHashes() {
        assertThat(people.findByUsername("scooby").orElseThrow().getPassword()).startsWith("$2").isNotEqualTo("scooby");
        loginAsScooby();
    }

    @Test
    void RISK001_aPasswordGivenAtRegistrationIsStoredHashed() {
        Page stepTwo = web.get("/register").formFor("Register.action").set("user.firstName", "New")
                .set("user.lastName", "Bie").set("user.username", "newbie").submit("gotoStep2");
        assertThat(stepTwo.formFor("Register.action").set("user.password", "secret1")
                .set("confirmPassword", "secret1").submit("register").status()).isEqualTo(302);

        assertThat(people.findByUsername("newbie").orElseThrow().getPassword()).startsWith("$2").doesNotContain("secret1");
        WebClient other = new WebClient(web.resolve(""));
        assertThat(other.get("/login").formFor("Login.action").set("username", "newbie")
                .set("password", "secret1").submit("login").status()).isEqualTo(302);
    }

    @Test
    void everyFormCarriesACsrfToken() {
        assertThat(web.get("/login").doc().select("form input[type=hidden][name=_csrf]")).hasSize(1);
        loginAsScooby();
        assertThat(web.get(ADMIN).doc().select("form")).hasSize(2)
                .allSatisfy(f -> assertThat(f.select("input[type=hidden][name=_csrf]").attr("value")).isNotBlank());
    }

    /**
     * The token is made as the request starts, so its cookie is set before any of the page is sent: a form
     * that asked for it only while rendering could be too late to set the cookie on a long page.
     */
    @Test
    void theTokenCookieIsSetEvenOnAResponseWithNoForm() {
        Page redirect = new WebClient(web.resolve("")).get("/bugs");

        assertThat(redirect.status()).isEqualTo(302);
        assertThat(redirect.headers().getOrDefault("set-cookie", java.util.List.of()))
                // Readable by the app's own scripts since W6.S8, so the SPA can send it back in a header.
                .anySatisfy(c -> assertThat(c).startsWith("XSRF-TOKEN=").doesNotContain("HttpOnly").contains("SameSite=Lax"))
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("HttpOnly"));
    }

    @Test
    void aFormPostedWithoutItsTokenIsRefusedAsNotSentFromAPage() {
        loginAsScooby();
        String before = people.find(1).orElseThrow().getFirstName();

        Page refused = web.get(ADMIN).formFor("AdministerPeople.action").remove("_csrf")
                .set("people[0].firstName", "Changed").submit("Save");

        assertThat(refused.status()).isEqualTo(400);
        assertThat(refused.doc().text()).contains(BadRequestPage.NOT_FROM_A_PAGE);
        assertThat(people.find(1).orElseThrow().getFirstName()).isEqualTo(before);
    }

    @Test
    void aTokenFromAnotherSessionIsRefused() {
        String theirs = new WebClient(web.resolve("")).get("/login").doc()
                .select("input[name=_csrf]").attr("value");

        Page refused = web.get("/login").formFor("Login.action").set("_csrf", theirs)
                .set("username", "scooby").set("password", "scooby").submit("login");

        assertThat(refused.status()).isEqualTo(400);
        assertThat(refused.doc().text()).contains(BadRequestPage.NOT_FROM_A_PAGE);
    }

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.context.ApplicationContext context;

    @Test
    void thereIsNoGeneratedUserBesideThePeopleWhoLogIn() {
        // Logins checks people's passwords itself (W4.S5); Boot's default user with a generated password,
        // logged at startup, was a second account nobody could use (W4.S8).
        assertThat(context.getBeanNamesForType(org.springframework.security.core.userdetails.UserDetailsService.class)).isEmpty();
    }
}
