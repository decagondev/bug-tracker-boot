package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/**
 * BUG-004: Login.jsp posted to "/examples/bugzooky/Login.action" whatever the app's context path, so the
 * app could only be logged in to at /examples. W3.S11's login page builds its addresses from the context
 * path; here the app runs at another one. Registration (W3.S13) and the layout's files are checked here too.
 */
@TestPropertySource(properties = "server.servlet.context-path=/elsewhere")
class LoginContextPathRegressionTest extends BugzookyWebTest {

    @Test
    void BUG004_theLoginFormPostsToTheAppsOwnAddress() {
        Page page = web.get("/bugzooky/Login.action");

        assertThat(page.doc().selectFirst("form").attr("action")).startsWith("/elsewhere/bugzooky/Login.action");
        assertThat(page.doc().select("a:contains(register)").attr("href")).startsWith("/elsewhere/bugzooky/Register.action");
    }

    @Test
    void BUG004_loggingInWorksAtAnotherContextPath() {
        Page in = loginAs("scooby", "scooby");

        assertThat(in.status()).isEqualTo(302);
        assertThat(in.location()).hasValueSatisfying(l -> assertThat(l).endsWith("/elsewhere/bugzooky/BugList.action"));
        assertThat(web.get("/bugzooky/BugList.action").status()).isEqualTo(200);
    }

    @Test
    void registeringWorksAtAnotherContextPath() {
        Page stepOne = web.get("/bugzooky/Register.action");
        assertThat(stepOne.doc().selectFirst("form").attr("action")).startsWith("/elsewhere/bugzooky/Register.action");
        Page stepTwo = stepOne.formFor("Register.action").set("user.firstName", "New").set("user.lastName", "Bie")
                .set("user.username", "elsewhere").submit("gotoStep2");

        Page done = stepTwo.formFor("Register.action").set("user.password", "secret1").set("confirmPassword", "secret1")
                .submit("register");

        assertThat(done.location()).hasValueSatisfying(l -> assertThat(l).matches(".*/elsewhere/bugzooky/BugList.action\\?__fsk=-?\\d+"));
        assertThat(web.follow(done).doc().select("ul.messages > li").text()).startsWith("Thank you for registering, New.");
    }

    @Test
    void theLayoutLinksItsFilesAtTheAppsOwnAddress() {
        Page page = web.get("/bugzooky/Register.action");

        assertThat(page.doc().select("link[rel=stylesheet]").eachAttr("href")).containsExactly("/elsewhere/bugzooky/bugzooky.css");
        assertThat(page.doc().select("head script[src]").eachAttr("src")).containsExactly("/elsewhere/bugzooky/bugzooky.js");
    }
}
