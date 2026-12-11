package com.legacytonew.bugzooky.web.mvc.bugs;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import net.sourceforge.stripes.util.CryptoUtil;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The bulk add/edit page on Spring MVC (W3.S8): what it shows, and which bugs, each expectation taken from
 * {@code BulkAddEditBugs.jsp} and {@code MultiBugActionBean} on the W3.S7 build and {@code baseline/wave-0}.
 */
class MultiBugPageTest extends BugzookyWebTest {

    private static final String BULK = MultiBugController.PATH;

    @Autowired
    BugService bugs;

    @BeforeEach
    void login() {
        loginAs("scooby", "scooby");
    }

    private static String errors(Page page) {
        return String.join(" / ", page.doc().select("#pageContent ol > li").eachText());
    }

    /** Each row as "id|hidden|component|owner|priority|short|long", selects by their chosen option's value. */
    private static List<String> rows(Document doc) {
        return doc.select("table.display tr:has(td)").stream().map(tr -> {
            Element hidden = tr.selectFirst("input[type=hidden]");
            return tr.selectFirst("td").ownText().strip() + "|" + hidden.val() + "|"
                    + tr.select("select").stream().map(s -> {
                        Element chosen = s.selectFirst("option[selected]");
                        return chosen == null ? "-" : chosen.val();
                    }).collect(Collectors.joining("|"))
                    + "|" + tr.select("textarea").stream().map(t -> t.wholeText()).collect(Collectors.joining("|"));
        }).collect(Collectors.toList());
    }

    private Page bulkEdit(String... ids) {
        StripesForm list = web.get(BugListController.PATH).formFor("MultiBug.action");
        for (String id : ids) {
            list.add("bugs", id);
        }
        return list.submit("view");
    }

    @Test
    void bulkAddShowsFiveBlankRowsWithNothingChosen() {
        Page add = web.get(BULK);

        assertThat(add.status()).isEqualTo(200);
        assertThat(add.doc().title()).isEqualTo("Bugzooky - Bulk Add/Edit Bugs");
        assertThat(add.doc().select(".sectionTitle").text()).isEqualTo("Bulk Add/Edit Bugs");
        assertThat(rows(add.doc())).containsExactlyElementsOf(java.util.Collections.nCopies(5, "||-|-|-||"));
        assertThat(add.doc().select("input[type=hidden][name^=bugs]").eachAttr("name"))
                .containsExactly("bugs[0]", "bugs[1]", "bugs[2]", "bugs[3]", "bugs[4]");
        assertThat(add.doc().select("input[type=hidden][name^=bugs]")).as("value=\"\", as the JSP wrote it")
                .allSatisfy(h -> assertThat(h.hasAttr("value")).isTrue());
        assertThat(add.body()).as("an empty text area, as Stripes wrote one with no value")
                .contains("<textarea name=\"bugs[0].shortDescription\"></textarea>");
        assertThat(add.doc().select("script:containsData(focus)")).as("the JSP's focus=\"\" put the cursor nowhere").isEmpty();
        assertThat(add.doc().select("[class=error]")).isEmpty();
    }

    @Test
    void theColumnsAndOptionsAreTheJsps() {
        Document doc = web.get(BULK).doc();

        assertThat(doc.select("table.display th").eachText())
                .containsExactly("ID", "Component", "Assigned To", "Priority", "Short Description", "Long Description");
        assertThat(doc.select("table.display th label")).allSatisfy(l -> assertThat(l.attributes().size()).isZero());
        assertThat(doc.select("select[name=bugs[0].component] option").eachAttr("value")).containsExactly("", "0", "1", "2", "3", "4");
        assertThat(doc.select("select[name=bugs[0].owner] option").eachText()).as("by id, not by name")
                .containsExactly("Select One", "scooby", "shaggy", "scrappy", "daphne", "velma", "fred");
        assertThat(doc.select("select[name=bugs[0].priority] option").eachAttr("value"))
                .containsExactly("", "Blocker", "Critical", "High", "Medium", "Low", "Trivial");
        assertThat(web.get(BULK).body()).as("\"Select One\" on a line of its own, the rest run together")
                .contains("<option value=\"\">Select One</option>\n\t\t\t\t\t\t\t<option value=\"0\">Component 0</option><option value=\"1\">");
    }

    @Test
    void theFormCarriesStripesHiddenFieldsForThisPage() {
        Document doc = web.get(BULK).doc();

        assertThat(doc.select("form").attr("action")).isEqualTo("/examples/bugzooky/MultiBug.action");
        assertThat(doc.select("form").attr("method")).isEqualTo("post");
        assertThat(CryptoUtil.decrypt(doc.select("input[name=_sourcePage]").val())).isEqualTo(BULK);
        String selects = IntStream.range(0, 5).mapToObj(i -> "bugs[" + i + "].component||bugs[" + i + "].owner||bugs[" + i + "].priority")
                .collect(Collectors.joining("||", "", "||"));
        assertThat(CryptoUtil.decrypt(doc.select("input[name=__fp]").val())).as("its selects, as Stripes combined them").isEqualTo(selects);
        assertThat(doc.select("input[type=submit]").eachAttr("name")).containsExactly("save");
    }

    @Test
    void bulkEditShowsOneRowPerTickedBugWithItsValues() {
        Page edit = bulkEdit("1", "3");

        assertThat(rows(edit.doc())).containsExactly(
                "1|1|2|4|Blocker|\nAnother bug!  Oh no!.|\nHow terrible - I found another bug.",
                "3|3|3|0|Critical|\nOh good lord - I found a fourth bug.|\nThat's it, you're all fired.  I need some better developers.");
        assertThat(edit.uri().getPath()).as("the list posts here").isEqualTo("/examples" + BULK);
    }

    @Test
    void theRowsFollowTheOrderTheBugsWereNamed() {
        assertThat(rows(web.get(BULK + "?bugs=3&bugs=1").doc())).extracting(r -> r.substring(0, 1)).containsExactly("3", "1");
    }

    @Test
    void storedTextIsPrintedAsText() {
        Bug bug = bugs.find(2).orElseThrow();
        bug.setShortDescription("<b>bold</b> & co");
        bugs.save(bug, null);

        Page edit = web.get(BULK + "?bugs=2");

        assertThat(edit.doc().select("textarea b")).isEmpty();
        assertThat(edit.doc().selectFirst("textarea[name=bugs[0].shortDescription]").wholeText()).isEqualTo("\n<b>bold</b> & co");
        assertThat(edit.body()).contains("&lt;b&gt;bold&lt;/b&gt; &amp; co");
    }

    @Test
    void idsAreTrimmed() {
        assertThat(rows(web.get(BULK + "?bugs=2&bugs=%201%20").doc())).extracting(r -> r.substring(0, 4)).containsExactly("2|2|", "1|1|");
    }

    @Test
    void aBlankIdIsSkipped() {
        // Stripes left blank values out before converting them.
        assertThat(rows(web.get(BULK + "?bugs=2&bugs=%20&bugs=").doc())).extracting(r -> r.substring(0, 4)).containsExactly("2|2|");
    }

    @Test
    void anIdThatFindsNoBugIsLeftOut() {
        assertThat(rows(bulkEdit("999", "1").doc())).hasSize(1).first().asString().startsWith("1|1|");
        assertThat(rows(web.get(BULK + "?bugs=999").doc())).as("none found: Bulk Add").hasSize(5);
    }

    @Test
    void anIdThatIsNotANumberIsListedAboveBlankRows() {
        Page page = web.get(BULK + "?bugs=1&bugs=%3Cb%3Ex");

        assertThat(page.status()).isEqualTo(200);
        assertThat(errors(page)).isEqualTo("The number <b>x is not a valid Bug ID");
        assertThat(page.doc().select("#pageContent ol b")).isEmpty();
        assertThat(rows(page.doc())).as("Stripes bound no bug").hasSize(5).allMatch(r -> r.startsWith("||"));
    }

    @Test
    void theListsButtonWithNothingFoundGoesBackToTheList() {
        Page back = bulkEdit("999");

        assertThat(back.doc().title()).isEqualTo("Bugzooky - Bug List");
        assertThat(errors(back)).isEqualTo(MultiBugController.NONE_SELECTED);
        assertThat(back.doc().select("input[name=bugs].error")).isEmpty();
    }

    @Test
    void aLinkNamingTheListsButtonWithNoBugAlsoGoesBackToTheList() {
        // The original couldn't find its way back without _sourcePage and showed Stripes' developer report.
        Page back = web.get(BULK + "?view=");

        assertThat(back.status()).isEqualTo(200);
        assertThat(back.doc().title()).isEqualTo("Bugzooky - Bug List");
        assertThat(errors(back)).isEqualTo(MultiBugController.NONE_SELECTED);
    }

    @Test
    void aPostNamingNoButtonShowsTheRowsItNames() {
        StripesForm form = bulkEdit("1", "3").formFor("MultiBug.action");

        Page shown = form.submitWithoutButton();

        assertThat(rows(shown.doc())).extracting(r -> r.substring(0, 1)).containsExactly("1", "3");
    }

    @Test
    void thePageNeedsALogin() {
        web.get("/bugzooky/Logout.action");

        Page page = web.get(BULK + "?bugs=1");

        assertThat(page.status()).isEqualTo(302);
        assertThat(page.location()).hasValueSatisfying(l -> assertThat(l).contains("/bugzooky/Login.action?targetUrl="));
    }

    @Test
    void theFooterHasNoLinkToAJspAndListsNoBulkAddEditBugsJsp() {
        Document doc = web.get(BULK).doc();

        assertThat(doc.select("#footer a").eachText()).doesNotContain("View this JSP");
        assertThat(doc.select("#footer option").eachText()).doesNotContain("/bugzooky/BulkAddEditBugs.jsp")
                .doesNotContain("/bugzooky/AdministerBugzooky.jsp").contains("/bugzooky/Register.jsp");
    }

    @Test
    void theHeaderLinksHereAsBefore() {
        assertThat(web.get(BugListController.PATH).doc().select("#navLinks a:containsOwn(Bulk Add)").attr("href"))
                .isEqualTo("/examples" + BULK);
        assertThat(web.get("/bugzooky/AdministerComponents.action").doc().select("#navLinks a:containsOwn(Bulk Add)").attr("href"))
                .as("the JSP header too").isEqualTo("/examples" + BULK);
    }

    @Test
    void theContentLanguageAndCharsetAreTheServers() {
        Page page = web.get(BULK);

        assertThat(page.header("Content-Language")).hasValue("en-GB");
        assertThat(page.header("Content-Type")).hasValue("text/html;charset=UTF-8");
    }

    @Test
    void otherMethodsAreNotAllowed() {
        assertThat(web.send("PUT", BULK).status()).isEqualTo(405);
        assertThat(web.send("DELETE", BULK).status()).isEqualTo(405);
    }
}
