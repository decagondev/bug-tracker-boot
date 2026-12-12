package com.legacytonew.bugzooky.web.legacy;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;

/** DEV-011 (W4.S6, ADR-013): the original's addresses send a browser on to the pages' new ones. */
class LegacyAddressesTest extends BugzookyWebTest {

    private String movedTo(String path) {
        Page page = web.get(path);
        assertThat(page.status()).as(path).isEqualTo(301);
        return page.header("Location").orElseThrow();
    }

    @Test
    void everyPageIsSentOnForGoodWithoutALogin() {
        assertThat(movedTo("/bugzooky/BugList.action")).isEqualTo("/examples/bugs");
        assertThat(movedTo("/bugzooky/SingleBug.action")).isEqualTo("/examples/bugs/new");
        assertThat(movedTo("/bugzooky/MultiBug.action")).isEqualTo("/examples/bugs/bulk");
        assertThat(movedTo("/bugzooky/AdministerComponents.action")).isEqualTo("/examples/admin/components");
        assertThat(movedTo("/bugzooky/AdministerPeople.action")).isEqualTo("/examples/admin/people");
        assertThat(movedTo("/bugzooky/Login.action")).isEqualTo("/examples/login");
        assertThat(movedTo("/bugzooky/Logout.action")).isEqualTo("/examples/logout");
        assertThat(movedTo("/bugzooky/Register.action")).isEqualTo("/examples/register");
    }

    @Test
    void theQueryIsKeptAndTheBugFormsIdBecomesItsPath() {
        assertThat(movedTo("/bugzooky/BugList.action?sort=id")).isEqualTo("/examples/bugs?sort=id");
        assertThat(movedTo("/bugzooky/MultiBug.action?bugs=1&bugs=3")).isEqualTo("/examples/bugs/bulk?bugs=1&bugs=3");
        assertThat(movedTo("/bugzooky/SingleBug.action?bug=2")).isEqualTo("/examples/bugs/2");
        assertThat(movedTo("/bugzooky/SingleBug.action?x=1&bug=2&bug=3")).isEqualTo("/examples/bugs/2?x=1&bug=3");
        assertThat(movedTo("/bugzooky/SingleBug.action?bug=")).isEqualTo("/examples/bugs/new");
        assertThat(movedTo("/bugzooky/SingleBug.action?bug=+")).isEqualTo("/examples/bugs/new");
        assertThat(movedTo("/bugzooky/SingleBug.action?bug=%3Ci%3Ex%26amp;")).isEqualTo("/examples/bugs/%3Ci%3Ex&amp%3B");
        assertThat(movedTo("/bugzooky/Login.action?targetUrl=%2Fbugs")).isEqualTo("/examples/login?targetUrl=%2Fbugs");
    }

    @Test
    void aSessionIdInTheAddressIsDropped() {
        assertThat(movedTo("/bugzooky/BugList.action;jsessionid=ABC123")).isEqualTo("/examples/bugs");
    }

    @Test
    void aHeadIsSentOnAndAPostKeepsItsMethodAndBody() {
        assertThat(web.send("HEAD", "/bugzooky/BugList.action").status()).isEqualTo(301);
        Page post = web.post("/bugzooky/BugList.action?_csrf=" + web.csrfToken());
        assertThat(post.status()).isEqualTo(308);
        assertThat(post.header("Location").orElseThrow()).startsWith("/examples/bugs?_csrf=");
        Page bugForm = web.post("/bugzooky/SingleBug.action?bug=2&_csrf=" + web.csrfToken());
        assertThat(bugForm.header("Location").orElseThrow()).as("a post goes where the form posts")
                .startsWith("/examples/bugs/form?bug=2&_csrf=");
    }

    @Test
    void aBookmarkStillOpensThePageAfterTheLogin() {
        loginAsScooby();
        Page page = web.follow(web.get("/bugzooky/SingleBug.action?bug=1"));

        assertThat(page.uri().getPath()).isEqualTo("/examples/bugs/1");
        assertThat(page.doc().select("input[name=bug.shortDescription]").val()).isNotBlank();
    }

    @Test
    void anAddressNoPageHadIsStillNotFound() {
        assertThat(web.get("/bugzooky/Nope.action").status()).isEqualTo(404);
    }
}
