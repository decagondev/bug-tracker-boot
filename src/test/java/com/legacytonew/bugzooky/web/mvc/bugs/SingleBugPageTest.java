package com.legacytonew.bugzooky.web.mvc.bugs;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Arrays;
import java.util.List;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.web.mvc.BadRequestPage;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import com.legacytonew.bugzooky.web.legacy.SealedLegacyForms;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.servlet.autoconfigure.MultipartProperties;
import org.springframework.boot.tomcat.autoconfigure.TomcatServerProperties;

/**
 * The single bug form on Spring MVC (W3.S5), with the Stripes save it still posts to. Each expectation
 * was read from AddEditBug.jsp's output first (captured 2026-12-11, before it was deleted).
 */
class SingleBugPageTest extends BugzookyWebTest {

    @org.springframework.beans.factory.annotation.Autowired
    SealedLegacyForms sealed;

    /** What a sealed form field says (W4.S2; Stripes' CryptoUtil decrypted it until then). */
    private String opened(String value) {
        return sealed.open(value).orElseThrow();
    }

    private static final String FORM = SingleBugController.PATH;

    @Autowired
    BugService bugs;

    @Autowired
    ComponentService components;

    @Autowired
    PersonService people;

    @BeforeEach
    void login() {
        loginAs("scooby", "scooby");
    }

    private static String errors(Page page) {
        return String.join(" / ", page.doc().select("#pageContent > ol > li").eachText());
    }

    private static Element field(Document doc, String name) {
        return doc.selectFirst("[name=" + name + "]");
    }

    private static String selected(Document doc, String name) {
        return String.join(",", doc.select("select[name=" + name + "] option[selected]").eachAttr("value"));
    }

    private static String checkedStatus(Document doc) {
        return String.join(",", doc.select("input[name=bug.status][checked]").eachAttr("value"));
    }

    private static List<String> focused(Document doc) {
        return doc.select("script").stream().map(Element::data).filter(s -> s.contains("focus()")).toList();
    }

    private static String rowValue(Document doc, String header) {
        return doc.select("table.leftRightForm tr").stream().filter(tr -> tr.selectFirst("th").text().equals(header))
                .findFirst().orElseThrow().selectFirst("td").ownText();
    }

    private StripesForm form(String path) {
        return web.get(path).formFor("SingleBug.action");
    }

    @Autowired
    private TomcatServerProperties tomcat;

    @Autowired
    private MultipartProperties multipart;

    @Test
    void theServerReadsARefusedPostOfUpToTwiceTheLimitSoItsSenderGetsTheReason() {
        // BUG-052: Tomcat discards at most max-swallow-size of a body it refuses, then closes the connection; with
        // the default 2 MB, an 11 MB post sometimes saw the connection close before the 400 page arrived.
        assertThat(tomcat.getMaxSwallowSize().toBytes())
                .isGreaterThanOrEqualTo(2 * multipart.getMaxRequestSize().toBytes());
    }

    @Test
    void anAttachmentUpToTheLimitIsSavedAndOneOverItIsRefusedWithTheReason() {
        // Stripes' limit, kept since W4.S2: 10 MB for the whole post. The original failed with a 500 over it.
        Page under = form("/bugs/1").file("newAttachment", "nine.bin", "application/octet-stream",
                new byte[9 * 1024 * 1024]).submit("save");
        assertThat(under.status()).isEqualTo(302);

        Page over = form("/bugs/1").set("bug.shortDescription", "changed")
                .file("newAttachment", "eleven.bin", "application/octet-stream", new byte[11 * 1024 * 1024]).submit("save");
        assertThat(over.status()).isEqualTo(400);
        assertThat(over.doc().select("p.message").text()).isEqualTo(BadRequestPage.TOO_LARGE);
        assertThat(bugs.find(1).orElseThrow().getShortDescription()).as("nothing saved").isNotEqualTo("changed");
        assertThat(bugs.find(1).orElseThrow().getAttachments()).extracting(a -> a.getName()).doesNotContain("eleven.bin");
    }

    @Test
    void theFormPostsToStripesWithItsHiddenFields() {
        Document doc = web.get(FORM).doc();

        Element form = doc.selectFirst("form");
        assertThat(form.attr("action")).isEqualTo("/examples/bugs/form");
        assertThat(form.attr("enctype")).isEqualTo("multipart/form-data");
        assertThat(form.attr("method")).isEqualTo("post");
        assertThat(opened(doc.select("input[name=_sourcePage]").val())).isEqualTo(FORM);
        assertThat(Arrays.asList(opened(doc.select("input[name=__fp]").val()).split("\\|\\|")))
                .as("Stripes lists a form's selects and checkboxes").containsExactlyInAnyOrder("bug.component", "bug.owner", "bug.priority");
        assertThat(doc.select("input[type=submit]").eachAttr("name")).containsExactly("save", "saveAndAgain");
    }

    @Test
    void theAddFormIsEmptyWithMediumAndNewChosen() {
        Document doc = web.get(FORM).doc();

        assertThat(doc.title()).isEqualTo("Bugzooky - Add/Edit Bug");
        assertThat(doc.select("#pageContent > div.sectionTitle").text()).isEqualTo("Add/Edit Bug");
        assertThat(rowValue(doc, "Bug ID:")).isEqualTo("n/a");
        assertThat(field(doc, "bug").val()).isEmpty();
        assertThat(rowValue(doc, "Opened On:")).isEmpty();
        assertThat(selected(doc, "bug.component")).isEmpty();
        assertThat(selected(doc, "bug.owner")).isEmpty();
        assertThat(selected(doc, "bug.priority")).isEqualTo("Medium");
        assertThat(checkedStatus(doc)).as("DEV-014").isEqualTo("New");
        for (String text : List.of("bug.dueDate", "bug.percentComplete", "bug.shortDescription")) {
            assertThat(field(doc, text).hasAttr("value")).as(text).isFalse();
            assertThat(field(doc, text).hasClass("error")).as(text).isFalse();
        }
        assertThat(field(doc, "bug.longDescription").html()).isEmpty();
        assertThat(doc.select("#pageContent > ol")).isEmpty();
        assertThat(doc.select("label.error, .error")).isEmpty();
    }

    @Test
    void theOptionsAreTheOriginals() {
        Document doc = web.get(FORM).doc();

        assertThat(doc.select("select[name=bug.component] option").eachAttr("value")).containsExactly("0", "1", "2", "3", "4");
        assertThat(doc.select("select[name=bug.component] option").eachText())
                .containsExactly("Component 0", "Component 1", "Component 2", "Component 3", "Component 4");
        assertThat(doc.select("select[name=bug.owner] option").eachAttr("value")).containsExactly("3", "5", "0", "2", "1", "4");
        assertThat(doc.select("select[name=bug.owner] option").eachText())
                .containsExactly("daphne", "fred", "scooby", "scrappy", "shaggy", "velma");
        assertThat(doc.select("select[name=bug.priority] option").eachText())
                .containsExactly("Blocker", "Critical", "High", "Medium", "Low", "Trivial");
        assertThat(doc.select("input[name=bug.status]").eachAttr("id"))
                .containsExactly("bug.status.New", "bug.status.Assigned", "bug.status.Resolved", "bug.status.Closed");
        assertThat(doc.select("label[for^=bug.status.]").eachText()).containsExactly("New", "Assigned", "Resolved", "Closed");
        assertThat(doc.select("th label").eachText()).containsExactly("Component", "Assigned To", "Priority", "Status",
                "Due Date", "Percent Complete", "Short Description", "Long Description");
    }

    @Test
    void ownersAreSortedAsTheServersLocaleSortsWordsNotByCharacterCode() {
        people.save(new Person("Yan", "pw", "Y", "An", "y@example.com"));

        assertThat(web.get(FORM).doc().select("select[name=bug.owner] option").eachText())
                .containsExactly("daphne", "fred", "scooby", "scrappy", "shaggy", "velma", "Yan");
    }

    @Test
    void theCursorStartsInTheShortDescription() {
        Document doc = web.get(FORM).doc();

        String id = field(doc, "bug.shortDescription").id();
        assertThat(id).matches("stripes--?\\d+");
        assertThat(focused(doc)).containsExactly(
                "setTimeout(function(){try{var z=document.getElementById('" + id + "');z.focus();z.select();}catch(e){}},1);");
        assertThat(doc.select("[id^=stripes-]")).hasSize(1);
    }

    @Test
    void theEditFormShowsTheBug() {
        Document doc = web.get("/bugs/1").doc();

        assertThat(rowValue(doc, "Bug ID:")).isEqualTo("1");
        assertThat(field(doc, "bug").val()).isEqualTo("1");
        assertThat(selected(doc, "bug.component")).isEqualTo("2");
        assertThat(selected(doc, "bug.owner")).isEqualTo("4");
        assertThat(selected(doc, "bug.priority")).isEqualTo("Blocker");
        assertThat(checkedStatus(doc)).isEqualTo("Assigned");
        assertThat(field(doc, "bug.shortDescription").val()).isEqualTo("Another bug!  Oh no!.");
        assertThat(StripesForm.textareaValue(field(doc, "bug.longDescription"))).isEqualTo("How terrible - I found another bug.");
    }

    @Test
    void theOpenDateIsTheMediumDateOrTheRawDateWithoutAnAcceptLanguage() {
        Bug bug = bugs.find(1).orElseThrow();
        String medium = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(bug.getOpenDate());

        assertThat(rowValue(web.get("/bugs/1").doc(), "Opened On:")).isEqualTo(medium);
        assertThat(rowValue(web.acceptLanguage(null).get("/bugs/1").doc(), "Opened On:"))
                .isEqualTo(bug.getOpenDate().toString());
    }

    @Test
    void aDueDateAndPercentAreShownInTheServersFormatsWhateverTheBrowserAsks() {
        Bug bug = bugs.find(3).orElseThrow();
        bug.setDueDate(java.sql.Date.valueOf("2026-12-31"));
        bug.setPercentComplete(0.5f);
        bugs.save(bug, null);

        for (String language : Arrays.asList("en-US", "de-DE", null)) {
            Document doc = web.acceptLanguage(language).get("/bugs/3").doc();
            assertThat(field(doc, "bug.dueDate").val()).as(language).isEqualTo("31 Dec 2026");
            assertThat(field(doc, "bug.percentComplete").val()).as(language).isEqualTo("50%");
        }
    }

    @Test
    void aLongDescriptionStartingWithALineBreakKeepsIt() {
        Bug bug = bugs.find(1).orElseThrow();
        bug.setLongDescription("\nsecond line");
        bugs.save(bug, null);

        Page page = web.get("/bugs/1");

        assertThat(page.body()).contains(">\n\nsecond line</textarea>");
        assertThat(StripesForm.textareaValue(field(page.doc(), "bug.longDescription"))).isEqualTo("\nsecond line");
    }

    @Test
    void aStoredBugWithNoStatusOffersNew() {
        Bug bug = bugs.find(2).orElseThrow();
        bug.setStatus(null);
        bugs.save(bug, null);

        assertThat(checkedStatus(web.get("/bugs/2").doc())).as("DEV-014").isEqualTo("New");
    }

    @Test
    void anUnknownIdIsTheAddForm() {
        Document doc = web.get("/bugs/999").doc();

        assertThat(rowValue(doc, "Bug ID:")).isEqualTo("n/a");
        assertThat(field(doc, "bug").val()).as("not echoed").isEmpty();
        assertThat(doc.select("#pageContent > ol")).isEmpty();
        assertThat(web.get("/bugs/").doc().select("#pageContent > ol")).isEmpty();
        assertThat(field(web.get("/bugs/%201%20").doc(), "bug").val()).as("trimmed, as Stripes did").isEqualTo("1");
    }

    @Test
    void aBadIdPutsTheCursorInTheHiddenFieldWithoutSelectingIt() {
        Document doc = web.get("/bugs/abc").doc();

        Element id = field(doc, "bug");
        assertThat(id.id()).matches("stripes--?\\d+");
        assertThat(focused(doc)).containsExactly(
                "setTimeout(function(){try{var z=document.getElementById('" + id.id() + "');z.focus();}catch(e){}},1);");
        assertThat(field(doc, "bug.shortDescription").hasAttr("id")).isFalse();
        assertThat(doc.select("#pageContent > div[style]").first().attr("style")).isEqualTo("color:#b72222; font-weight: bold");
        assertThat(doc.select("#pageContent > ol > li").attr("style")).isEqualTo("color: #b72222;");
    }

    @Test
    void aFailedSaveShowsWhatWasTypedWithTheErrorsInFieldOrder() {
        Page back = form("/bugs/2").set("bug.component", "1").set("bug.owner", "0").set("bug.priority", "Low")
                .set("bug.status", "Closed").set("bug.dueDate", "garbage").set("bug.percentComplete", "abc")
                .set("bug.shortDescription", "").set("bug.longDescription", "<b>x</b>").submit("save");

        assertThat(back.status()).isEqualTo(200);
        assertThat(back.uri().getPath()).isEqualTo("/examples" + FORM);
        Document doc = back.doc();
        assertThat(errors(back)).isEqualTo("The value (garbage) entered in field Due Date must be a valid date"
                + " / The value (abc) entered in field Percent Complete must be a valid number"
                + " / Short Description is a required field");
        assertThat(rowValue(doc, "Bug ID:")).isEqualTo("2");
        assertThat(selected(doc, "bug.component")).isEqualTo("1");
        assertThat(selected(doc, "bug.owner")).isEqualTo("0");
        assertThat(selected(doc, "bug.priority")).isEqualTo("Low");
        assertThat(checkedStatus(doc)).isEqualTo("Closed");
        assertThat(field(doc, "bug.dueDate").val()).isEqualTo("garbage");
        assertThat(field(doc, "bug.percentComplete").val()).isEqualTo("abc");
        assertThat(field(doc, "bug.shortDescription").attr("value")).isEmpty();
        assertThat(field(doc, "bug.shortDescription").hasAttr("value")).isTrue();
        assertThat(StripesForm.textareaValue(field(doc, "bug.longDescription"))).isEqualTo("<b>x</b>");
        assertThat(doc.select(".error").eachAttr("name")).containsExactly("bug.dueDate", "bug.percentComplete", "bug.shortDescription");
        assertThat(doc.select("label.error").eachText()).containsExactly("Due Date", "Percent Complete", "Short Description");
        String id = field(doc, "bug.dueDate").id();
        assertThat(focused(doc)).containsExactly(
                "setTimeout(function(){try{var z=document.getElementById('" + id + "');z.focus();z.select();}catch(e){}},1);");
    }

    @Test
    void aRequiredFieldLeftOutOfThePostIsInErrorWithNoValue() {
        // Stripes' rule for a field in error: what was typed, else the bug's value, else nothing.
        Page back = form(FORM).set("bug.longDescription", "x").remove("bug.shortDescription").submit("save");

        assertThat(back.status()).isEqualTo(200);
        assertThat(errors(back)).isEqualTo("Short Description is a required field");
        Element description = field(back.doc(), "bug.shortDescription");
        assertThat(description.hasClass("error")).isTrue();
        assertThat(description.hasAttr("value")).isFalse();
    }

    @Test
    void withSeveralFieldsInErrorTheCursorGoesToTheFirstOnThePage() {
        // Stripes focuses the first field the form registered that has errors: page order, not error order.
        Document selectFirst = form("/bugs/2").set("bug.shortDescription", "").set("bug.dueDate", "z")
                .set("bug.owner", "x").submit("save").doc();
        assertThat(focused(selectFirst)).containsExactly("setTimeout(function(){try{var z=document.getElementById('"
                + field(selectFirst, "bug.owner").id() + "');z.focus();}catch(e){}},1);");

        Document textFirst = form("/bugs/2").set("bug.shortDescription", "").set("bug.percentComplete", "p")
                .set("bug.dueDate", "z").submit("save").doc();
        assertThat(focused(textFirst)).containsExactly("setTimeout(function(){try{var z=document.getElementById('"
                + field(textFirst, "bug.dueDate").id() + "');z.focus();z.select();}catch(e){}},1);");
    }

    @Test
    void aFailedNewBugShowsItsConvertedValuesAndTypedTextEscaped() {
        Page back = form(FORM).set("bug.component", "1").set("bug.owner", "0").set("bug.priority", "Low")
                .set("bug.dueDate", "<i>&amp;").set("bug.percentComplete", "50").set("bug.shortDescription", "new one")
                .set("bug.longDescription", "").submit("save");

        Document doc = back.doc();
        assertThat(errors(back)).isEqualTo("The value (<i>&amp;) entered in field Due Date must be a valid date"
                + " / Long Description is a required field");
        assertThat(doc.select("#pageContent ol i")).isEmpty();
        assertThat(rowValue(doc, "Bug ID:")).isEqualTo("n/a");
        assertThat(field(doc, "bug").val()).isEmpty();
        assertThat(field(doc, "bug.dueDate").val()).isEqualTo("<i>&amp;");
        assertThat(field(doc, "bug.percentComplete").val()).as("as Stripes converted it").isEqualTo("50%");
        assertThat(field(doc, "bug.shortDescription").val()).isEqualTo("new one");
        assertThat(checkedStatus(doc)).as("New, as offered").isEqualTo("New");
        assertThat(field(doc, "bug.longDescription").hasClass("error")).isTrue();
        assertThat(field(doc, "bug.longDescription").html()).isEmpty();
        assertThat(back.body()).contains("class=\"error\">\n</textarea>");
    }

    @Test
    void aFieldInErrorThatIsNotTextGetsTheCursorWithoutASelection() {
        Page back = form("/bugs/2").set("bug.priority", "Bogus").submit("save");

        Document doc = back.doc();
        assertThat(errors(back)).isEqualTo("The value \"Bogus\" is not a valid value for field Priority");
        assertThat(selected(doc, "bug.priority")).isEmpty();
        Element priority = field(doc, "bug.priority");
        assertThat(priority.hasClass("error")).isTrue();
        assertThat(focused(doc)).containsExactly(
                "setTimeout(function(){try{var z=document.getElementById('" + priority.id() + "');z.focus();}catch(e){}},1);");
    }

    @Test
    void aBadStatusPutsTheCursorOnTheFirstRadio() {
        Page back = form("/bugs/2").set("bug.status", "Bogus").submit("save");

        Document doc = back.doc();
        assertThat(checkedStatus(doc)).isEmpty();
        assertThat(doc.select("input[name=bug.status].error")).hasSize(4);
        assertThat(focused(doc)).containsExactly(
                "setTimeout(function(){try{var z=document.getElementById('bug.status.New');z.focus();}catch(e){}},1);");
    }

    @Test
    void aGoodSaveStillGoesThroughStripesToTheList() {
        Page saved = form("/bugs/1").set("bug.shortDescription", "Changed").submit("save");

        assertThat(saved.status()).isEqualTo(302);
        assertThat(saved.location()).hasValueSatisfying(l -> assertThat(l).endsWith("/examples/bugs"));
        assertThat(bugs.find(1).orElseThrow().getShortDescription()).isEqualTo("Changed");
    }

    @Test
    void saveAndAddAnotherReopensTheBugHere() {
        Page saved = form("/bugs/1").set("bug.shortDescription", "Again").submit("saveAndAgain");

        Page reopened = web.follow(saved);
        assertThat(reopened.uri().toString()).endsWith("/bugs/1");
        assertThat(field(reopened.doc(), "bug.shortDescription").val()).isEqualTo("Again");
    }

    @Test
    void aPostNamingNoEventShowsTheFormAsBefore() {
        Page shown = form("/bugs/1").submitWithoutButton();

        assertThat(shown.status()).isEqualTo(200);
        assertThat(shown.doc().title()).isEqualTo("Bugzooky - Add/Edit Bug");
        assertThat(rowValue(shown.doc(), "Bug ID:")).isEqualTo("1");
        assertThat(shown.doc().select("#pageContent > ol")).isEmpty();
    }

    @Test
    void anotherMethodIsNotAllowed() throws Exception {
        HttpResponse<String> put = HttpClient.newHttpClient().send(HttpRequest.newBuilder(web.resolve(FORM))
                .PUT(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());

        assertThat(put.statusCode()).isEqualTo(405);
    }

    @Test
    void theFormNeedsALogin() {
        web = new com.legacytonew.bugzooky.support.WebClient(URI.create(web.resolve("/").toString().replaceAll("/$", "")));

        Page page = web.get("/bugs/1");

        assertThat(page.status()).isEqualTo(302);
        assertThat(page.location()).hasValueSatisfying(l -> assertThat(l)
                .contains("/examples/login").endsWith("?targetUrl=%2Fbugs%2F1"));
    }
}
