package com.legacytonew.bugzooky.web.legacy;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;

/**
 * The original's addresses (ADR-005, W9.S5): each sends a browser for good, in one step, to the React
 * app's screen for it. Until W9.S5 they went by way of the addresses the pages had from W4.S6 (DEV-011).
 */
class LegacyAddressesTest extends BugzookyWebTest {

    private String movedTo(String path) {
        Page page = web.get(path);
        assertThat(page.status()).as(path).isEqualTo(301);
        return page.header("Location").orElseThrow();
    }

    @Test
    void everyAddressGoesStraightToTheAppsScreenForGoodWithoutALogin() {
        assertThat(movedTo("/bugzooky/BugList.action")).isEqualTo("/examples/app/bugs");
        assertThat(movedTo("/bugzooky/SingleBug.action")).isEqualTo("/examples/app/bugs/new");
        assertThat(movedTo("/bugzooky/MultiBug.action")).isEqualTo("/examples/app/bugs/bulk");
        assertThat(movedTo("/bugzooky/AdministerComponents.action")).isEqualTo("/examples/app/admin/components");
        assertThat(movedTo("/bugzooky/AdministerPeople.action")).isEqualTo("/examples/app/admin/people");
        assertThat(movedTo("/bugzooky/Login.action")).isEqualTo("/examples/app/login");
        assertThat(movedTo("/bugzooky/Register.action")).isEqualTo("/examples/app/register");
    }

    @Test
    void theBugFormsIdBecomesTheScreensPathAndTheRestOfTheQueryIsDropped() {
        assertThat(movedTo("/bugzooky/SingleBug.action?bug=2")).isEqualTo("/examples/app/bugs/2");
        assertThat(movedTo("/bugzooky/SingleBug.action?x=1&bug=2&bug=3")).as("the first bug named").isEqualTo("/examples/app/bugs/2");
        assertThat(movedTo("/bugzooky/SingleBug.action?bug=")).isEqualTo("/examples/app/bugs/new");
        assertThat(movedTo("/bugzooky/SingleBug.action?bug=+")).isEqualTo("/examples/app/bugs/new");
        assertThat(movedTo("/bugzooky/SingleBug.action?bug=%3Ci%3Ex%26amp;")).isEqualTo("/examples/app/bugs/%3Ci%3Ex&amp%3B");
        assertThat(movedTo("/bugzooky/BugList.action?sort=id")).as("the screens take none of the pages' parameters")
                .isEqualTo("/examples/app/bugs");
        assertThat(movedTo("/bugzooky/Login.action?targetUrl=%2Fbugs")).isEqualTo("/examples/app/login");
    }

    @Test
    void theLogoutAddressLeadsToTheLoginScreenAndLogsNobodyOut() {
        loginAsScooby();

        assertThat(movedTo("/bugzooky/Logout.action")).isEqualTo("/examples/app/login");

        assertThat(web.get("/api/v1/auth/me").status()).as("a link can't log someone out: the app's Logout button posts")
                .isEqualTo(200);
    }

    @Test
    void aSessionIdInTheAddressIsDropped() {
        assertThat(movedTo("/bugzooky/BugList.action;jsessionid=ABC123")).isEqualTo("/examples/app/bugs");
    }

    @Test
    void aHeadIsSentOnAndNothingAnswersAPost() {
        assertThat(web.send("HEAD", "/bugzooky/BugList.action").status()).isEqualTo(301);
        assertThat(web.post("/bugzooky/BugList.action").status()).as("the pages that took posts are gone (W9.S4)").isEqualTo(405);
    }

    @Test
    void aBookmarkOpensTheScreenInTheApp() {
        Page page = web.followingMovedAddresses().get("/bugzooky/SingleBug.action?bug=1");

        assertThat(page.status()).isEqualTo(200);
        assertThat(page.uri().getPath()).isEqualTo("/examples/app/bugs/1");
        assertThat(page.body()).contains("<div id=\"root\">");
    }

    @Test
    void anAddressNoPageHadIsStillNotFound() {
        assertThat(web.get("/bugzooky/Nope.action").status()).isEqualTo(404);
    }
}
