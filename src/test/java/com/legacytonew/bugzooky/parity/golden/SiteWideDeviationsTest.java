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
    void theFootersSourceViewerLinkAndMenuAreRemovedAndNothingElse() {
        String menu = "() (select) = <none>; options: /examples/bugzooky/view/WEB-INF/src/Bug.java=/WEB-INF/src/Bug.java"
                + " | /examples/bugzooky/view;jsessionid=<SESSION>/bugzooky/Register.jsp=/bugzooky/Register.jsp";
        ObjectNode baseline = snapshot("View this JSP -> /examples/bugzooky/view;jsessionid=<SESSION>/bugzooky/Register.jsp",
                "Edit -> /e", "Stripes -> http://www.stripesframework.org");
        ((ObjectNode) baseline.path("response").path("page")).putArray("controlsOutsideForms")
                .add("status (select) = New; options: New=New | Open=Open").add(menu);

        assertThat(SiteWideDeviations.applyToBaseline(baseline)).containsExactly("DEV-003");
        assertThat(baseline.path("response").path("page").path("links").toString())
                .isEqualTo("[\"Edit -> /e\",\"Stripes -> http://www.stripesframework.org\"]");
        assertThat(baseline.path("response").path("page").path("controlsOutsideForms").toString())
                .isEqualTo("[\"status (select) = New; options: New=New | Open=Open\"]");
    }

    @Test
    void theLinkAloneIsRemovedAndReported() {
        ObjectNode baseline = snapshot("View this JSP -> /examples/bugzooky/view/bugzooky/Register.jsp", "Edit -> /e");

        assertThat(SiteWideDeviations.applyToBaseline(baseline)).containsExactly("DEV-003");
        assertThat(baseline).isEqualTo(snapshot("Edit -> /e"));
    }

    @Test
    void theMenuAloneIsRemovedToo() {
        ObjectNode baseline = snapshot("Edit -> /e");
        ((ObjectNode) baseline.path("response").path("page")).putArray("controlsOutsideForms")
                .add("() (select) = <none>; options: /examples/bugzooky/view/WEB-INF/src/Bug.java=/WEB-INF/src/Bug.java");

        assertThat(SiteWideDeviations.applyToBaseline(baseline)).containsExactly("DEV-003");
        assertThat(baseline.path("response").path("page").path("controlsOutsideForms")).isEmpty();
    }

    @Test
    void linksAndMenusThatOnlyLookLikeTheViewerStay() {
        ObjectNode page = snapshot("View this JSP -> /elsewhere/Register.jsp", "Viewer -> /examples/bugzooky/view/x");
        ((ObjectNode) page.path("response").path("page")).putArray("controlsOutsideForms")
                .add("() (select) = <none>; options: /examples/bugzooky/view/a.java=a | /other=b")
                .add("x (select) = <none>; options: /examples/bugzooky/view/a.java=a")
                .add("() (select) = <none>; options: /other=b");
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

        assertThat(SiteWideDeviations.applyToBaseline(page)).contains("DEV-009");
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
    void stepTwoOfRegistrationLosesItsHiddenCopiesOfStepOne() throws Exception {
        ObjectNode page = (ObjectNode) JSON.readTree("""
                {"response": {"page": {"forms": [{"action": "/examples/bugzooky/Register.action", "fields": [
                  "user.password (password) = ", "confirmPassword (password) = ", "register (submit) = Create Account",
                  "_sourcePage (hidden) = <ENC>", "user.username (hidden) = newbie", "user.firstName (hidden) = New",
                  "user.lastName (hidden) = Bie", "__fp (hidden) = <ENC>"]}]}}}
                """);

        assertThat(SiteWideDeviations.applyToBaseline(page)).contains("DEV-031");
        assertThat(page.path("response").path("page").path("forms").get(0).path("fields").toString()).isEqualTo(
                "[\"user.password (password) = \",\"confirmPassword (password) = \",\"register (submit) = Create Account\","
                        + "\"_sourcePage (hidden) = <ENC>\",\"__fp (hidden) = <ENC>\"]");
    }

    @Test
    void stepOneAndOtherFormsKeepTheirFields() throws Exception {
        ObjectNode page = (ObjectNode) JSON.readTree("""
                {"response": {"page": {"forms": [
                  {"action": "/examples/bugzooky/Register.action", "fields": ["user.username (text) = newbie",
                    "user.firstName (hidden) = New", "gotoStep2 (submit) = Next"]},
                  {"action": "/examples/bugzooky/Other.action", "fields": ["user.username (hidden) = x", "register (submit) = Go"]},
                  {"action": "/examples/bugzooky/Register.action", "fields": ["register (submit) = Create Account",
                    "user.username (hidden)x = y", "user.email (hidden) = e"]}]}}}
                """);
        ObjectNode before = page.deepCopy();

        assertThat(SiteWideDeviations.removeStepOneCopies(page)).isFalse();
        assertThat(page).isEqualTo(before);
    }

    @Test
    void aPageWithoutThePeopleFormGetsNoPasswordColumn() throws Exception {
        ObjectNode page = (ObjectNode) JSON.readTree("""
                {"response": {"page": {"forms": [{"action": "/examples/bugzooky/Login.action", "fields": ["people[0].email (text) = "]}],
                  "text": "ID Username First Name Last Name Email x"}}}
                """);
        ObjectNode before = page.deepCopy();

        assertThat(SiteWideDeviations.addPasswordColumn(page)).isFalse();
        assertThat(page).isEqualTo(before);
    }

    @Test
    void theOriginalsAddressesMoveToTheNewOnesAsAGetOrAPostWouldBeSent() {
        assertThat(SiteWideDeviations.moveAddresses("Bug List -> /examples/bugzooky/BugList.action"))
                .isEqualTo("Bug List -> /examples/bugs");
        assertThat(SiteWideDeviations.moveAddresses("/examples/bugzooky/SingleBug.action?bug=3&x=1"))
                .isEqualTo("/examples/bugs/3?x=1");
        assertThat(SiteWideDeviations.moveAddresses("/examples/bugzooky/Login.action;jsessionid=<SESSION>?targetUrl=x"))
                .isEqualTo("/examples/login;jsessionid=<SESSION>?targetUrl=x");
        assertThat(SiteWideDeviations.moveAddresses("/examples/bugzooky/SingleBug.action", false)).isEqualTo("/examples/bugs/form");
        assertThat(SiteWideDeviations.moveAddresses("/examples/bugzooky/Nope.action")).isEqualTo("/examples/bugzooky/Nope.action");
        assertThat(SiteWideDeviations.moveTargets("?targetUrl=%2Fbugzooky%2FBugList.action%3Fsort%3Did"))
                .isEqualTo("?targetUrl=%2Fbugs%3Fsort%3Did");
        assertThat(SiteWideDeviations.moveTargets("?targetUrl=%2Fattachment%2F1%2F0")).isEqualTo("?targetUrl=%2Fattachment%2F1%2F0");
    }

    @Test
    void aSnapshotsFormActionsAndPostedPathMoveAsPosts() throws Exception {
        ObjectNode page = (ObjectNode) new com.fasterxml.jackson.databind.ObjectMapper().readTree(
                "{\"request\":{\"method\":\"POST\",\"path\":\"/examples/bugzooky/SingleBug.action\"},"
                + "\"response\":{\"redirect\":\"/examples/bugzooky/SingleBug.action?bug=4\",\"page\":{\"forms\":"
                + "[{\"action\":\"/examples/bugzooky/SingleBug.action\"}],\"links\":[\"Add Bug -> /examples/bugzooky/SingleBug.action\"]}}}");

        assertThat(SiteWideDeviations.applyToBaseline(page)).containsExactly("DEV-011");
        assertThat(page.at("/request/path").asText()).isEqualTo("/examples/bugs/form");
        assertThat(page.at("/response/redirect").asText()).isEqualTo("/examples/bugs/4");
        assertThat(page.at("/response/page/forms/0/action").asText()).isEqualTo("/examples/bugs/form");
        assertThat(page.at("/response/page/links/0").asText()).isEqualTo("Add Bug -> /examples/bugs/new");
    }

    @Test
    void anEditFormGetsAVersionAfterEachStoredBugsIdOnly() throws Exception {
        com.fasterxml.jackson.databind.node.ObjectNode snapshot = (com.fasterxml.jackson.databind.node.ObjectNode)
                new com.fasterxml.jackson.databind.ObjectMapper().readTree("""
                {"response": {"page": {"forms": [
                  {"method": "post", "fields": ["bug (hidden) = 2", "bug.component (select) = 1"]},
                  {"method": "post", "fields": ["bugs[0] (hidden) = 1", "bugs[0].owner (select) = 4",
                                                "bugs[1] (hidden) = ", "bugs[2] (hidden) = 3"]},
                  {"method": "post", "fields": ["bug (hidden) = "]},
                  {"method": "get", "fields": ["bug (hidden) = 2"]}]}}}""");

        assertThat(SiteWideDeviations.addVersionFields(snapshot)).isTrue();

        var forms = snapshot.path("response").path("page").path("forms");
        assertThat(forms.get(0).path("fields").toString()).isEqualTo(
                "[\"bug (hidden) = 2\",\"bug.version (hidden) = <VERSION>\",\"bug.component (select) = 1\"]");
        assertThat(forms.get(1).path("fields").toString()).isEqualTo("[\"bugs[0] (hidden) = 1\","
                + "\"bugs[0].version (hidden) = <VERSION>\",\"bugs[0].owner (select) = 4\",\"bugs[1] (hidden) = \","
                + "\"bugs[2] (hidden) = 3\",\"bugs[2].version (hidden) = <VERSION>\"]");
        assertThat(forms.get(2).path("fields").toString()).as("a new bug has no version").doesNotContain("version");
        assertThat(forms.get(3).path("fields").toString()).as("a form that doesn't post").doesNotContain("version");
        assertThat(SiteWideDeviations.addVersionFields(snapshot)).as("added once").isFalse();
    }
}
