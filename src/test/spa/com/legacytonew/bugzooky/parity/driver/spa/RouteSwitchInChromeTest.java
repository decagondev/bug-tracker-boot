package com.legacytonew.bugzooky.parity.driver.spa;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.testsupport.TestResetController;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/**
 * The pages' addresses in a real browser (W9.S2; for every address since W9.S4, when the pages went): a
 * person who opens one of them, the entry address or one of the original's lands on the app's screen for
 * it, logs in there, and can reload it.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles(TestResetController.PROFILE)
class RouteSwitchInChromeTest {

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path}")
    private String contextPath;

    private BrowserContext context;
    private Page page;

    @BeforeEach
    void openABrowser() {
        context = SpaDriver.browser().newContext();
        page = context.newPage();
    }

    @AfterEach
    void closeIt() {
        context.close();
    }

    private String root() {
        return "http://localhost:" + port + contextPath;
    }

    private void heading(String text) {
        page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName(text).setLevel(1)).waitFor();
    }

    private void logIn() {
        heading("Sign in");
        page.getByLabel("Username").fill("scooby");
        page.getByLabel("Password").fill("scooby");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Sign in")).click();
    }

    @Test
    void aPagesAddressOpensTheAppsScreenAfterItsLogin() {
        page.navigate(root() + "/bugs/3");

        logIn();
        heading("Edit Bug");
        assertThat(page.url()).isEqualTo(root() + "/app/bugs/3");

        page.reload();
        heading("Edit Bug");
    }

    @Test
    void theEntryAddressOpensTheAppsLoginAndThenTheList() {
        page.navigate(root() + "/");

        logIn();
        heading("Bug List");
        assertThat(page.url()).isEqualTo(root() + "/app/bugs");
    }

    @Test
    void theOriginalsAddressForABugOpensTheAppsFormForIt() {
        page.navigate(root() + "/bugzooky/SingleBug.action?bug=2");

        logIn();
        heading("Edit Bug");
        assertThat(page.url()).matches(Pattern.quote(root()) + "/app/bugs/2");
    }

    @Test
    void anOldAttachmentLinkOpensTheLoginAndThenItsBug() {
        page.navigate(root() + "/attachment/3/0");
        logIn();
        heading("Edit Bug");
        assertThat(page.url()).isEqualTo(root() + "/app/bugs/3");
    }
}
