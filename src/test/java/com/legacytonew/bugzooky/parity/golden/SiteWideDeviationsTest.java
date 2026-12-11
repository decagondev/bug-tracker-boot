package com.legacytonew.bugzooky.parity.golden;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

class SiteWideDeviationsTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static ObjectNode snapshot(String... links) {
        ObjectNode s = JSON.createObjectNode();
        var array = s.putObject("response").putObject("page").putArray("links");
        for (String link : links) {
            array.add(link);
        }
        return s;
    }

    @Test
    void theDeadExamplesLinkIsRemovedAndNothingElse() {
        ObjectNode baseline = snapshot("<< Back To Examples Index -> ../index.html", "Bug List -> /x",
                "Back To Examples Index -> elsewhere.html");

        assertThat(SiteWideDeviations.applyToBaseline(baseline)).containsExactly("DEV-017");
        assertThat(baseline).isEqualTo(snapshot("Bug List -> /x", "Back To Examples Index -> elsewhere.html"));
    }

    @Test
    void aMovedJspLeavesTheSourceListAndItsPageLosesViewThisJsp() {
        String select = "() (select) = <none>; options: /v/bugzooky/AddEditBug.jsp=/bugzooky/AddEditBug.jsp"
                + " | /v/bugzooky/BulkAddEditBugs.jsp=/bugzooky/BulkAddEditBugs.jsp | /v/bugzooky/Exit.jsp=/bugzooky/Exit.jsp | /v;jsessionid=<SESSION>/bugzooky/BugList.jsp=/bugzooky/BugList.jsp | /v/bugzooky/Login.jsp=/bugzooky/Login.jsp";
        ObjectNode baseline = snapshot("View this JSP -> /v;jsessionid=<SESSION>/bugzooky/BugList.jsp", "Edit -> /e");
        ((ObjectNode) baseline.path("response").path("page")).putArray("controlsOutsideForms").add(select);

        assertThat(SiteWideDeviations.applyToBaseline(baseline)).containsExactly("DEV-021");
        assertThat(baseline.path("response").path("page").path("links").toString()).isEqualTo("[\"Edit -> /e\"]");
        assertThat(baseline.path("response").path("page").path("controlsOutsideForms").get(0).asText()).isEqualTo(
                "() (select) = <none>; options: /v/bugzooky/Exit.jsp=/bugzooky/Exit.jsp"
                        + " | /v/bugzooky/Login.jsp=/bugzooky/Login.jsp");
    }

    @Test
    void anotherPagesViewThisJspAndAnOptionOnlyEndingLikeItStay() {
        ObjectNode page = snapshot("View this JSP -> /v/bugzooky/Login.jsp");
        ((ObjectNode) page.path("response").path("page")).putArray("controlsOutsideForms")
                .add("x (select) = <none>; options: /v/OldBugList.jsp=/OldBugList.jsp")
                .add("y (text) = BugList.jsp");
        ObjectNode before = page.deepCopy();

        assertThat(SiteWideDeviations.applyToBaseline(page)).isEmpty();
        assertThat(page).isEqualTo(before);
    }

    @Test
    void aPageWithoutTheLinkIsLeftAlone() {
        ObjectNode page = snapshot("Bug List -> /x");

        assertThat(SiteWideDeviations.applyToBaseline(page)).isEmpty();
        assertThat(page).isEqualTo(snapshot("Bug List -> /x"));
    }

    @Test
    void aResponseThatIsNotAPageIsLeftAlone() {
        ObjectNode download = JSON.createObjectNode();
        download.putObject("response").putObject("body").put("length", 5);
        ObjectNode before = download.deepCopy();

        assertThat(SiteWideDeviations.applyToBaseline(download)).isEmpty();
        assertThat(download).isEqualTo(before);
    }

    @Test
    void thePeopleFormGainsAPasswordColumnOnItsNewRowsOnly() throws Exception {
        ObjectNode page = (ObjectNode) JSON.readTree("""
                {"response": {"page": {
                  "forms": [
                    {"action": "/examples/bugzooky/AdministerPeople.action", "fields": [
                      "people[0] (hidden) = 0", "people[0].username (text) = scooby", "people[0].email (text) = s@m.tv",
                      "people[1].username (text) = ab", "people[1].email (text) = ",
                      "people[2].username (text) = ", "people[2].email (text) = ", "Save (submit) = Save Changes"]},
                    {"action": "/examples/bugzooky/AdministerComponents.action", "fields": ["components[0].name (text) = x"]}],
                  "tables": [["ID | Username | First Name | Last Name | Email", "0", ""], ["ID | Component Name", "0"]],
                  "text": "People ID Username First Name Last Name Email 0 Components"}}}
                """);

        assertThat(SiteWideDeviations.applyToBaseline(page)).containsExactly("DEV-009");
        JsonNode p = page.path("response").path("page");
        assertThat(p.path("forms").get(0).path("fields").toString()).isEqualTo("[\"people[0] (hidden) = 0\","
                + "\"people[0].username (text) = scooby\",\"people[0].email (text) = s@m.tv\",\"people[1].username (text) = ab\","
                + "\"people[1].email (text) = \",\"people[1].password (password) = \",\"people[2].username (text) = \","
                + "\"people[2].email (text) = \",\"people[2].password (password) = \",\"Save (submit) = Save Changes\"]");
        assertThat(p.path("forms").get(1).path("fields")).hasSize(1);
        assertThat(p.path("tables").get(0).get(0).asText()).isEqualTo("ID | Username | First Name | Last Name | Email | Password");
        assertThat(p.path("tables").get(1).get(0).asText()).isEqualTo("ID | Component Name");
        assertThat(p.path("text").asText()).isEqualTo("People ID Username First Name Last Name Email Password 0 Components");
    }

    @Test
    void aPageWithoutThePeopleFormGetsNoPasswordColumn() throws Exception {
        ObjectNode page = (ObjectNode) JSON.readTree("""
                {"response": {"page": {"forms": [{"action": "/examples/bugzooky/Login.action", "fields": ["people[0].email (text) = "]}],
                  "text": "ID Username First Name Last Name Email x"}}}
                """);
        ObjectNode before = page.deepCopy();

        assertThat(SiteWideDeviations.applyToBaseline(page)).isEmpty();
        assertThat(page).isEqualTo(before);
    }
}
