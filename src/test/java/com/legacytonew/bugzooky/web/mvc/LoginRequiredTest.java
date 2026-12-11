package com.legacytonew.bugzooky.web.mvc;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

/**
 * The Spring MVC login check (W3.S2) against the legacy one (BHV-001), and the login both share
 * through the {@code user} session attribute.
 */
@Import(SecurityPreviewConfig.class)
class LoginRequiredTest extends BugzookyWebTest {

    private static final String QUERY = "?bug=1&note=a%20b%26c&x=%C3%A9";

    @Test
    void anAnonymousRequestIsSentToLoginLikeALegacyPage() {
        Page legacy = web.get("/bugzooky/BugList.action" + QUERY);
        Page spring = web.get(SecurityPreviewConfig.PROTECTED + QUERY);

        assertThat(legacy.status()).isEqualTo(302);
        assertThat(spring.status()).isEqualTo(302);
        assertThat(spring.location().orElseThrow())
                .isEqualTo(legacy.location().orElseThrow().replace("BugList.action", "ProtectedPreview.action"));
        assertThat(spring.location().orElseThrow()).contains("Login.action?targetUrl=");
    }

    @Test
    void theLegacyLoginAddressShowsTheFormEmptyOrCarryingWhereTheUserWasGoing() {
        // Where Stripes' own login check sent people, until W3.S10 moved the last page it guarded.
        Page empty = web.get("/bugzooky/Login.action");
        Page carrying = web.get("/bugzooky/Login.action?targetUrl=/bugzooky/BugList.action");

        assertThat(empty.status()).isEqualTo(200);
        assertThat(empty.doc().select("input[name=username]").attr("value")).isEmpty();
        assertThat(empty.doc().select("input[name=targetUrl]").attr("value")).isEmpty();
        assertThat(carrying.doc().select("input[name=targetUrl]").attr("value")).isEqualTo("/bugzooky/BugList.action");
    }

    @Test
    void stripesOwnLoginCheckSendsToTheSpringLoginWithTheQuery() {
        // The source viewer is the last page Stripes guards (W3.S11); its check names the address, not the bean.
        Page sent = web.get("/bugzooky/view/bugzooky/Register.jsp?x=1");

        assertThat(sent.status()).isEqualTo(302);
        assertThat(sent.location()).hasValueSatisfying(l -> assertThat(l)
                .contains("/bugzooky/Login.action").endsWith("targetUrl=%2Fbugzooky%2Fview%2Fbugzooky%2FRegister.jsp%3Fx%3D1"));
        Page login = web.follow(sent);
        assertThat(login.doc().select("input[name=targetUrl]").val()).isEqualTo("/bugzooky/view/bugzooky/Register.jsp?x=1");
    }

    @Test
    void aPostIsSentToLoginToo() {
        Page spring = web.post(SecurityPreviewConfig.PROTECTED);

        assertThat(spring.status()).isEqualTo(302);
        assertThat(spring.location().orElseThrow()).endsWith("/bugzooky/Login.action?targetUrl=%2Fbugzooky%2FProtectedPreview.action");
    }

    @Test
    void aLoginOnTheLegacyPageOpensSpringPages() {
        loginAsScooby();

        Page page = web.get(SecurityPreviewConfig.PROTECTED);

        assertThat(page.status()).isEqualTo(200);
        assertThat(page.body()).isEqualTo("signed in as scooby");
    }

    @Test
    void theLoginRedirectTakesYouBackToTheSpringPage() {
        Page redirect = web.get(SecurityPreviewConfig.PROTECTED + "?bug=1");
        Page loggedIn = web.follow(redirect).formFor("Login.action").set("username", "scooby")
                .set("password", "scooby").submit("login");

        assertThat(loggedIn.location().orElseThrow()).endsWith(SecurityPreviewConfig.PROTECTED + "?bug=1");
        assertThat(web.follow(loggedIn).body()).isEqualTo("signed in as scooby");
    }

    @Test
    void aLegacyLogoutClosesSpringPagesAgain() {
        loginAsScooby();
        web.get("/bugzooky/Logout.action");

        assertThat(web.get(SecurityPreviewConfig.PROTECTED).status()).isEqualTo(302);
    }

    @Test
    void publicEndpointsAreOpen() {
        assertThat(web.get(SecurityPreviewConfig.OPEN_METHOD).body()).isEqualTo("open method");
        assertThat(web.get(SecurityPreviewConfig.PUBLIC).body()).isEqualTo("open class");
    }

    @Test
    void springBootsOwnErrorPageIsNotBehindTheLogin() {
        Page missing = web.get("/no-such-page.html");

        assertThat(missing.status()).isEqualTo(404);
        assertThat(missing.location()).isEmpty();
    }
}
