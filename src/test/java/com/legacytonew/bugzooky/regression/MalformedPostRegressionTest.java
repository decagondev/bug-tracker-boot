package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * RISK-005 / DEV-010: a form post the pages could never have sent gets HTTP 400 with a message, and
 * changes nothing. The original saved part of a bug, showed Stripes' developer page, or failed with 500.
 */
class MalformedPostRegressionTest extends BugzookyWebTest {

    @Autowired
    BugService bugs;

    private StripesForm bugForm(int id) {
        return web.get("/bugzooky/SingleBug.action?bug=" + id).formFor("SingleBug.action");
    }

    private static void assertBadRequest(Page page, String message) {
        assertThat(page.status()).as(page.toString()).isEqualTo(400);
        assertThat(page.header("Content-Type")).hasValueSatisfying(ct -> assertThat(ct).startsWith("text/html"));
        assertThat(page.doc().title()).isEqualTo("Bugzooky - Bad Request");
        assertThat(page.doc().select("p.message").text()).isEqualTo(message);
        assertThat(page.body()).doesNotContain("Exception", "at net.sourceforge", "at org.");
    }

    @Test
    void RISK005_aBodyThatCantBeDecodedIsRefusedAndSavesNothing() {
        loginAsScooby();
        Bug before = bugs.find(1).orElseThrow();
        String component = before.getComponent().getName();

        Page page = bugForm(1).submitWithRawValue("save", "bug.percentComplete", "150%");

        assertBadRequest(page, "The request could not be read: its form data is not properly encoded.");
        Bug after = bugs.find(1).orElseThrow();
        assertThat(after.getComponent()).as("component").isNotNull();
        assertThat(after.getComponent().getName()).isEqualTo(component);
        assertThat(after.getPercentComplete()).isEqualTo(before.getPercentComplete());
        assertThat(after.getPriority()).isEqualTo(before.getPriority());
    }

    @Test
    void RISK005_aBugFormWithoutItsSourcePageIsRefusedEvenWithErrors() {
        loginAsScooby();

        Page page = bugForm(1).set("bug.shortDescription", "").remove("_sourcePage").submit("save");

        assertBadRequest(page, "This form was not sent from a Bugzooky page, so it can't be processed.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not-encrypted", "/bugzooky/AddEditBug.jsp"})
    void RISK005_aSourcePageStripesDidntWriteIsRefusedToo(String forged) {
        loginAsScooby();

        Page page = bugForm(1).set("bug.shortDescription", "").set("_sourcePage", forged).submit("save");

        assertBadRequest(page, "This form was not sent from a Bugzooky page, so it can't be processed.");
    }

    @Test
    void RISK005_aBugFormWithoutItsSourcePageSavesNothing() {
        loginAsScooby();

        Page page = bugForm(1).set("bug.shortDescription", "Changed by a crafted post").remove("_sourcePage").submit("save");

        assertBadRequest(page, "This form was not sent from a Bugzooky page, so it can't be processed.");
        assertThat(bugs.find(1).orElseThrow().getShortDescription()).isNotEqualTo("Changed by a crafted post");
    }

    @Test
    void RISK005_aBugFormNamingTwoEventsIsABadRequestNotAServerError() {
        loginAsScooby();
        String description = bugs.find(1).orElseThrow().getShortDescription();

        Page page = bugForm(1).set("bug.shortDescription", "Two events").add("saveAndAgain", "x").submit("save");

        assertBadRequest(page, "This form was not sent from a Bugzooky page, so it can't be processed.");
        assertThat(bugs.find(1).orElseThrow().getShortDescription()).isEqualTo(description);
    }

    @Test
    void RISK005_aLoginWithoutItsSourcePageIsABadRequestNotAServerError() {
        Page page = web.get("/bugzooky/Login.action").formFor("Login.action")
                .set("username", "nobody").set("password", "x").remove("_sourcePage").submit("login");

        assertBadRequest(page, "This form was not sent from a Bugzooky page, so it can't be processed.");
    }

    @Test
    void RISK005_anAnonymousCraftedPostStillGoesToLoginFirst() {
        Page form = web.get("/bugzooky/Login.action");
        Page page = form.formFor("Login.action").remove("_sourcePage").set("username", "").submit("login");
        assertThat(page.status()).isEqualTo(400);

        Page protectedPost = web.post("/bugzooky/SingleBug.action");
        assertThat(protectedPost.status()).as("a protected page without a session").isEqualTo(302);
        assertThat(protectedPost.location()).hasValueSatisfying(l -> assertThat(l).contains("Login.action"));
    }

    @Test
    void ordinaryFormsStillWork() {
        loginAsScooby();

        Page saved = bugForm(1).set("bug.shortDescription", "An ordinary save").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(bugs.find(1).orElseThrow().getShortDescription()).isEqualTo("An ordinary save");
    }
}
