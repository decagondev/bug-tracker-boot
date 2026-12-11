package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * BUG-033: the JSPs answered when asked for directly, without logging in, so anyone could read every
 * user's email address on {@code AdministerBugzooky.jsp} and the components on {@code AddEditBug.jsp}.
 * They are views for the action beans' forwards; asked for directly they don't exist (DEV-022).
 */
class DirectJspRequestRegressionTest extends BugzookyWebTest {

    @ParameterizedTest
    @ValueSource(strings = {"AdministerBugzooky.jsp", "AddEditBug.jsp", "BulkAddEditBugs.jsp", "Login.jsp", "Exit.jsp",
            "Register.jsp", "Register2.jsp", "taglibs.jsp", "layout/standard.jsp", "layout/header.jsp"})
    void BUG033_aJspAskedForDirectlyIsNotFound(String jsp) {
        Page page = web.get("/bugzooky/" + jsp);

        assertThat(page.status()).as(jsp).isEqualTo(404);
        assertThat(page.body()).as(jsp).doesNotContain("mystery.machine.tv", "Component 0");
    }

    @Test
    void BUG033_notEvenWhenLoggedIn() {
        loginAs("scooby", "scooby");

        assertThat(web.get("/bugzooky/AdministerBugzooky.jsp").status()).isEqualTo(404);
    }

    @Test
    void BUG033_theEntryPageAndTheActionsStillWork() {
        assertThat(web.get("/bugzooky/index.jsp").doc().title()).isEqualTo("Bugzooky - Login");
        loginAs("scooby", "scooby");
        assertThat(web.get("/bugzooky/AdministerComponents.action").doc().select("input[value=scooby@mystery.machine.tv]"))
                .isNotEmpty();
        assertThat(web.get("/bugzooky/view/bugzooky/AdministerBugzooky.jsp").body()).as("the source viewer").contains("&lt;stripes:form");
        assertThat(web.get("/bugzooky/Logout.action").doc().title()).isEqualTo("Bugzooky - Thank You For Using Bugzooky");
    }
}
