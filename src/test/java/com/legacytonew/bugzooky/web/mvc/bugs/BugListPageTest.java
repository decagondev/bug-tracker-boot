package com.legacytonew.bugzooky.web.mvc.bugs;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import net.sourceforge.stripes.util.CryptoUtil;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The bug list on Spring MVC (W3.S4), with the Stripes form that still posts from it. Each expectation
 * was read from the JSP page first (BugList.jsp, before it was deleted).
 */
class BugListPageTest extends BugzookyWebTest {

    @BeforeEach
    void login() {
        loginAs("scooby", "scooby");
    }

    private Page list() {
        return web.get(BugListController.PATH);
    }

    private static String errors(Page page) {
        return String.join(" / ", page.doc().select("form > ol > li").eachText());
    }

    private static String boxes(Page page) {
        StringBuilder out = new StringBuilder();
        for (Element box : page.doc().select("input[name=bugs]")) {
            out.append(box.val()).append(box.hasAttr("checked") ? "x" : "").append(box.hasClass("error") ? "!" : "").append(' ');
        }
        return out.toString().trim();
    }

    @Test
    void theFormCarriesStripesHiddenFieldsForThisPage() {
        Document doc = list().doc();

        assertThat(doc.select("form").attr("action")).isEqualTo("/examples/bugzooky/MultiBug.action");
        assertThat(CryptoUtil.decrypt(doc.select("input[name=_sourcePage]").val())).isEqualTo(BugListController.PATH);
        assertThat(CryptoUtil.decrypt(doc.select("input[name=__fp]").val())).as("as BugList.jsp wrote it").isEqualTo("bugs||");
    }

    @Test
    void aBulkEditWithNothingTickedComesBackToTheListWithAnError() {
        Page back = list().formFor("MultiBug.action").submit("view");

        assertThat(back.status()).isEqualTo(200);
        assertThat(back.doc().title()).as(back.body()).isEqualTo("Bugzooky - Bug List");
        assertThat(errors(back)).isEqualTo("You must select at least one bug to edit.");
        assertThat(back.doc().select("form > div").first().attr("style")).isEqualTo("color:#b72222; font-weight: bold");
        assertThat(boxes(back)).isEqualTo("0 1 2 3 4");
    }

    @Test
    void aBadIdComesBackWithBothErrorsTheGoodBoxesTickedAndEveryBoxFlagged() {
        Page back = list().formFor("MultiBug.action").add("bugs", "1").add("bugs", "<b>x").add("bugs", "3").submit("view");

        // DEV-016 (W3.S5): the original named the field ("The number Bugs is not a valid Bug ID").
        assertThat(errors(back)).isEqualTo("You must select at least one bug to edit. / The number <b>x is not a valid Bug ID");
        assertThat(back.doc().select("form > ol b")).as("the typed value is text").isEmpty();
        assertThat(boxes(back)).isEqualTo("0! 1x! 2! 3x! 4!");
    }

    @Test
    void aGoodBulkEditStillOpensTheBulkPage() {
        Page bulk = list().formFor("MultiBug.action").add("bugs", "2").add("bugs", "4").submit("view");

        assertThat(bulk.doc().title()).isEqualTo("Bugzooky - Bulk Add/Edit Bugs");
    }

    @Test
    void bugsNamedInTheAddressAreTicked() {
        assertThat(boxes(web.get(BugListController.PATH + "?bugs=1&bugs=x&bugs=4"))).isEqualTo("0 1x 2 3 4x");
    }

    @Test
    void aPostThatNoPageSentIsRefused() {
        Page page = web.post(BugListController.PATH);

        assertThat(page.status()).as(page.body()).isEqualTo(405);
        assertThat(page.header("Allow")).hasValue("GET, HEAD");
    }

    @Test
    void theContentLanguageIsTheServersWhateverTheBrowserAsks() {
        assertThat(list().header("Content-Language")).hasValue("en-GB");
    }

    @Test
    void theFooterHasNoLinkToAJspAndListsNoBugListJsp() {
        Document doc = list().doc();

        assertThat(doc.select("#footer a").eachText()).doesNotContain("View this JSP");
        assertThat(doc.select("#footer option").eachText()).doesNotContain("/bugzooky/BugList.jsp")
                .doesNotContain("/bugzooky/AdministerBugzooky.jsp").contains("/bugzooky/Register.jsp");
    }

    @Test
    void theEditLinksOpenEachBug() {
        assertThat(list().doc().select("table.display a").eachAttr("href")).containsExactly(
                "/examples/bugzooky/SingleBug.action?bug=0", "/examples/bugzooky/SingleBug.action?bug=1",
                "/examples/bugzooky/SingleBug.action?bug=2", "/examples/bugzooky/SingleBug.action?bug=3",
                "/examples/bugzooky/SingleBug.action?bug=4");
    }

    @Test
    void registeringShowsTheWelcomeOnTheListWithTheNameAsText() {
        Page step2 = web.get("/bugzooky/Register.action").formFor("Register.action")
                .set("user.username", "markup1").set("user.firstName", "<b>Mark</b>").set("user.lastName", "Up")
                .submit("gotoStep2");
        Page done = step2.formFor("Register.action").set("user.password", "secret1").set("confirmPassword", "secret1")
                .submit("register");
        assertThat(done.location()).hasValueSatisfying(l -> assertThat(l).contains("/bugzooky/BugList.action?__fsk="));

        Page landed = web.follow(done);

        assertThat(landed.doc().select("ul.messages li").eachText()).containsExactly(
                "Thank you for registering, <b>Mark</b>. Your account has been created with username 'markup1'.");
        assertThat(landed.doc().select("ul.messages b")).as("DEV-019: the original printed the name as markup").isEmpty();
        assertThat(web.get(BugListController.PATH).doc().select("ul.messages")).as("shown once").isEmpty();
    }
}
