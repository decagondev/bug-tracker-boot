package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * BUG-031: the legacy pages printed some stored text as HTML, so anyone who could edit a name, a
 * component or a bug could put script into other people's pages. The welcome line is fixed (DEV-018);
 * the bug list is fixed when it moves to Thymeleaf (DEV-019, W3.S4) and is pinned as it is until then.
 */
class StoredMarkupRegressionTest extends BugzookyWebTest {

    private static final List<String> PAGES = List.of("/bugzooky/BugList.action", "/bugzooky/SingleBug.action?bug=1",
            "/bugzooky/MultiBug.action", "/bugzooky/AdministerComponents.action");

    @Autowired
    PersonService people;

    @Autowired
    ComponentService components;

    @Autowired
    BugService bugs;

    @BeforeEach
    void markupInStoredText() {
        Person owner = people.save(new Person("<u>user</u>", "pw", "<b>First</b>", "<i>Last</i>", "m@example.com"));
        components.saveAndDelete(List.of(new Component("<s>Comp</s>")), new int[0]);
        Component component = components.findAll().stream().filter(c -> c.getName().startsWith("<s>"))
                .findFirst().orElseThrow();
        Bug bug = bugs.find(1).orElseThrow();
        bug.setShortDescription("<em>short</em>");
        bug.setComponent(component);
        bug.setOwner(owner);
        bugs.save(bug, null);
        assertThat(loginAs("<u>user</u>", "pw").status()).isEqualTo(302);
    }

    @Test
    void BUG031_theWelcomeLineShowsTheNameAsText() {
        for (String path : PAGES) {
            Document doc = web.get(path).doc();
            assertThat(doc.select("#loginInfo *")).as(path).extracting(Element::tagName).containsExactly("a");
            assertThat(doc.select("#loginInfo").text()).as(path).isEqualTo("Welcome: <b>First</b> <i>Last</i> | Logout");
        }
    }

    @Test
    void BUG031_theFormsAlreadyShowStoredTextAsText() {
        for (String path : PAGES.subList(1, PAGES.size())) {
            assertThat(web.get(path).doc().select("#pageContent u, #pageContent s, #pageContent em")).as(path).isEmpty();
        }
    }

    @Test
    void BUG031_theBugListStillPrintsStoredTextAsMarkupUntilDev019() {
        // Legacy behaviour, kept until the bug list moves to Thymeleaf (W3.S4). Fails then: update it.
        Document list = web.get("/bugzooky/BugList.action").doc();

        assertThat(list.select("table.display td > em").eachText()).containsExactly("short");
        assertThat(list.select("table.display td > s").eachText()).containsExactly("Comp");
        assertThat(list.select("table.display td > u").eachText()).containsExactly("user");
    }
}
