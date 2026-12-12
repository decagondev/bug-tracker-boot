package com.legacytonew.bugzooky.web.mvc;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;

/**
 * The Thymeleaf layout (W3.S1) against the JSP layout it replaces (BHV-044): a page on the
 * new layout must look to a browser, and to the parity harness, like a legacy page.
 */
@Import(LayoutPreviewConfig.class)
class LayoutTest extends BugzookyWebTest {

    @Autowired
    PersonService people;

    private static final String PREVIEW = LayoutPreviewConfig.PATH + "?title=Bug%20List";

    /**
     * The JSP layout as the last JSP page drew it, recorded just before W3.S13 deleted it, logged in and not
     * (golden/layout/jsp-layout.json): the bug list until W3.S4, the bug form until W3.S5, the bulk page until
     * W3.S8, the admin page until W3.S10, the login page until W3.S11 and the registration page until then
     * were compared live.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> jspLayout(String which) throws java.io.IOException {
        try (var in = LayoutTest.class.getResourceAsStream("/golden/layout/jsp-layout.json")) {
            Map<String, Object> layout = (Map<String, Object>) new com.fasterxml.jackson.databind.ObjectMapper()
                    .readValue(in, Map.class).get(which);
            // The pages moved to their new addresses in W4.S6 (DEV-011).
            layout.put("links", ((java.util.List<String>) layout.get("links")).stream()
                    .map(com.legacytonew.bugzooky.parity.golden.SiteWideDeviations::moveAddresses).toList());
            return layout;
        }
    }

    @Test
    void aLoggedInPageMatchesTheLegacyLayout() throws java.io.IOException {
        loginAsScooby();
        Page preview = web.get(LayoutPreviewConfig.PATH + "?title=Register");

        assertThat(preview.status()).as(preview.toString()).isEqualTo(200);
        assertThat(layout(preview.doc())).isEqualTo(jspLayout("loggedIn"));
        assertThat(preview.doc().select("#loginInfo").text()).isEqualTo("Welcome: Scooby Doo | Logout");
    }

    @Test
    void anAnonymousPageMatchesTheLegacyLayout() throws java.io.IOException {
        Page preview = web.get(LayoutPreviewConfig.PATH + "?title=Register");

        assertThat(layout(preview.doc())).isEqualTo(jspLayout("anonymous"));
        assertThat(preview.doc().select("#loginInfo").text()).isEmpty();
    }

    @Test
    void theRegistrationPagesUseTheLayout() throws java.io.IOException {
        Map<String, Object> expected = jspLayout("anonymous");

        assertThat(layout(web.get("/register").doc())).isEqualTo(expected);
    }

    @Test
    void thePageContentsSitUnderTheTitle() {
        Element content = web.get(PREVIEW).doc().getElementById("pageContent");

        assertThat(content.child(0).className()).isEqualTo("sectionTitle");
        assertThat(content.select("#previewContents").text()).isEqualTo("The page's own contents.");
    }

    @Test
    void messagesAreListedLikeStripesMessages() {
        Document doc = web.get(PREVIEW + "&message=Bug+saved&message=Another").doc();

        assertThat(doc.select("#pageContent > ul.messages > li").eachText()).containsExactly("Bug saved", "Another");
        assertThat(web.get(PREVIEW).doc().select("ul.messages")).isEmpty();
    }

    @Test
    void theFooterOffersNoSourceViewer() {
        // DEV-003 (W3.S12): the footer kept only "Built on Stripes", on the JSP layout too.
        Element footer = web.get(LayoutPreviewConfig.PATH).doc().getElementById("footer");

        assertThat(footer.select("a")).extracting(Element::text).containsExactly("Stripes");
        assertThat(footer.select("select")).isEmpty();
        assertThat(footer.text()).isEqualTo("Built on Stripes");
    }

    @Test
    void theNameIsTextNotMarkup() {
        // A name is shown with th:text, so it can't put markup into every page.
        people.save(new Person("marked", "marked", "<b>Bold</b>", "<i>Up</i>", "m@example.com"));
        assertThat(loginAs("marked", "marked").status()).isEqualTo(302);
        Document doc = web.get(PREVIEW).doc();

        assertThat(doc.select("#loginInfo *")).extracting(Element::tagName).containsExactly("a");
        assertThat(doc.select("#loginInfo").text()).isEqualTo("Welcome: <b>Bold</b> <i>Up</i> | Logout");
    }

    @Test
    void everyPageTemplateDeclaresTheLegacyDoctype() throws java.io.IOException {
        String layout = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/templates/layout/standard.html"));
        String doctype = layout.substring(0, layout.indexOf('\n'));
        assertThat(doctype).startsWith("<!DOCTYPE html PUBLIC");
        List<java.nio.file.Path> pages = new ArrayList<>();
        for (String root : List.of("src/main/resources/templates", "src/test/resources/templates")) {
            try (var files = java.nio.file.Files.walk(java.nio.file.Path.of(root))) {
                files.filter(f -> f.toString().endsWith(".html"))
                        .filter(f -> !f.startsWith(java.nio.file.Path.of(root, "layout"))).forEach(pages::add);
            }
        }
        assertThat(pages).as("page templates").isNotEmpty();
        for (java.nio.file.Path page : pages) {
            assertThat(java.nio.file.Files.readString(page)).as(page.toString()).startsWith(doctype + "\n");
        }
    }

    /**
     * What the layout puts on a page: the head's title, styles and scripts; every element with an id or
     * class outside the page's own contents, in order; the header and footer text; and every link and
     * menu option outside the contents. Session ids in URLs are left out: whether a URL carries one
     * depends on whether the session is new, not on the layout.
     */
    static Map<String, Object> layout(Document doc) {
        Document copy = doc.clone();
        Element content = copy.getElementById("pageContent");
        content.children().stream().filter(e -> !e.hasClass("sectionTitle")).forEach(Element::remove);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("doctype", copy.documentType() == null ? null : copy.documentType().outerHtml());
        m.put("title", copy.title());
        m.put("styles", copy.select("head link").eachAttr("href"));
        m.put("scripts", copy.select("head script").eachAttr("src"));
        List<String> skeleton = new ArrayList<>();
        for (Element e : copy.body().select("*")) {
            if (e.hasAttr("id") || !e.className().isEmpty()) {
                skeleton.add(e.tagName() + (e.hasAttr("id") ? "#" + e.id() : "")
                        + (e.className().isEmpty() ? "" : "." + e.className()) + " in " + e.parent().tagName());
            }
        }
        m.put("skeleton", skeleton);
        m.put("pageHeader", copy.select("#pageHeader").text());
        m.put("loginInfo", copy.select("#loginInfo").text());
        m.put("sectionTitle", copy.select(".sectionTitle").text());
        m.put("links", copy.select("a").stream().map(a -> a.text() + " -> " + noSession(a.attr("href"))).toList());
        m.put("footerText", copy.select("#footer").first().ownText());
        m.put("options", copy.select("#footer option").stream()
                .map(o -> o.text() + " -> " + noSession(o.attr("value"))).toList());
        m.put("selectStyle", copy.select("#footer select").attr("style"));
        m.put("selectOnChange", copy.select("#footer select").attr("onchange"));
        return m;
    }

    private static String noSession(String url) {
        return url.replaceAll(";jsessionid=[^/?#;]*", "");
    }
}
