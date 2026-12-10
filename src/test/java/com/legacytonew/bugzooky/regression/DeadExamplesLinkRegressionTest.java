package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;

/**
 * BUG-005: the header's "<< Back To Examples Index" link pointed at the Stripes examples index, which
 * was never ported, so it was a 404 on every page. DEV-017 removes it.
 */
class DeadExamplesLinkRegressionTest extends BugzookyWebTest {

    private static final List<String> PAGES = List.of("/bugzooky/BugList.action", "/bugzooky/SingleBug.action",
            "/bugzooky/MultiBug.action", "/bugzooky/AdministerComponents.action");

    @Test
    void BUG005_noPageLinksToTheMissingExamplesIndex() {
        assertThat(web.get("/bugzooky/Login.action").doc().select("a[href$=index.html]")).as("login page").isEmpty();
        loginAsScooby();
        for (String path : PAGES) {
            Page page = web.get(path);
            assertThat(page.status()).as(path).isEqualTo(200);
            assertThat(page.doc().select("a[href$=index.html]")).as(path).isEmpty();
            assertThat(page.doc().select("#navLinks a").eachText()).as(path)
                    .containsExactly("Bug List", "Add Bug", "Bulk Add", "Administer");
        }
    }

    @Test
    void BUG005_theLinkReallyWentNowhere() {
        assertThat(web.get("/index.html").status()).isEqualTo(404);
    }
}
