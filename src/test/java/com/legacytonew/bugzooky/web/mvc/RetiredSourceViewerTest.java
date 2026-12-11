package com.legacytonew.bugzooky.web.mvc;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;

/**
 * The legacy source viewer is retired (W3.S12, DEV-003): its addresses are not found, logged in or not,
 * and no page offers it.
 */
class RetiredSourceViewerTest extends BugzookyWebTest {

    private static final List<String> ADDRESSES = List.of("/bugzooky/view/bugzooky/Register.jsp",
            "/bugzooky/view/bugzooky/taglibs.jsp", "/bugzooky/view/bugzooky/layout/standard.jsp",
            "/bugzooky/view/WEB-INF/src/RegisterActionBean.java", "/bugzooky/view/WEB-INF/src/Bug.java",
            "/bugzooky/view/WEB-INF/web.xml", "/bugzooky/view", "/bugzooky/view/");

    @Test
    void itsAddressesAreNotFoundWithoutALogin() {
        for (String address : ADDRESSES) {
            Page page = web.get(address + "?x=1");
            assertThat(page.status()).as(address).isEqualTo(404);
            assertThat(page.location()).as(address + " sends nobody to the login").isEmpty();
        }
    }

    @Test
    void itsAddressesAreNotFoundLoggedIn() {
        loginAsScooby();
        for (String address : ADDRESSES) {
            Page page = web.get(address);
            assertThat(page.status()).as(address).isEqualTo(404);
            assertThat(page.body()).as(address).doesNotContain("stripes:").doesNotContain("package ");
        }
    }

    @Test
    void noPageOffersIt() {
        Page register = web.get("/bugzooky/Register.action");
        Page login = web.get("/bugzooky/Login.action");
        loginAsScooby();
        for (Page page : List.of(register, login, web.get("/bugzooky/BugList.action"),
                web.get("/bugzooky/SingleBug.action"), web.get("/bugzooky/MultiBug.action?addBugs="),
                web.get("/bugzooky/AdministerComponents.action"))) {
            assertThat(page.doc().select("#footer").text()).as(page.toString()).isEqualTo("Built on Stripes");
            assertThat(page.doc().select("#footer select, a[href*=/bugzooky/view]")).as(page.toString()).isEmpty();
        }
    }
}
