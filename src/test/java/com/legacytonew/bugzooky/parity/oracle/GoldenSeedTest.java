package com.legacytonew.bugzooky.parity.oracle;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Proves seed.json is the app's real starting data, both inside the app (every field, through the
 * services that hold the one copy of the data since W2.S4) and on the pages users see. If the seed ever
 * changes, this fails before any scenario does.
 */
class GoldenSeedTest extends BugzookyWebTest {

    private static final tools.jackson.databind.json.JsonMapper JSON = tools.jackson.databind.json.JsonMapper.builder().build();

    private final GoldenSeed seed = GoldenSeed.load();

    @Autowired
    ComponentService components;

    @Autowired
    PersonService people;

    @Autowired
    BugService bugs;

    @Test
    void componentsMatchTheApp() {
        List<Component> actual = components.findAll();

        assertThat(actual).hasSameSizeAs(seed.components());
        for (Component c : actual) {
            assertThat(c.getName()).as("component " + c.getId()).isEqualTo(seed.component(c.getId()).name());
        }
    }

    @Test
    void peopleMatchTheApp() {
        List<Person> actual = people.findAll();

        assertThat(actual).hasSameSizeAs(seed.people());
        for (Person p : actual) {
            GoldenSeed.Person g = seed.person(p.getId());
            assertThat(List.of(p.getUsername(), p.getFirstName(), p.getLastName(), p.getEmail()))
                    .as("person " + p.getId())
                    .containsExactly(g.username(), g.firstName(), g.lastName(), g.email());
            // Stored as a BCrypt hash since W4.S5 (RISK-001, DEV-005): the seed's password still logs in.
            assertThat(people.passwordMatches(p, g.password())).as("person " + p.getId() + "'s password").isTrue();
        }
    }

    @Test
    void bugsMatchTheApp() {
        List<Bug> actual = bugs.findAll();

        assertThat(actual).hasSameSizeAs(seed.bugs());
        for (Bug b : actual) {
            GoldenSeed.Bug g = seed.bug(b.getId());
            String as = "bug " + b.getId();
            assertThat(b.getShortDescription()).as(as).isEqualTo(g.shortDescription());
            assertThat(b.getLongDescription()).as(as).isEqualTo(g.longDescription());
            assertThat(b.getStatus().name()).as(as).isEqualTo(g.status());
            assertThat(b.getPriority().name()).as(as).isEqualTo(g.priority());
            assertThat(b.getComponent().getId()).as(as).isEqualTo(g.componentId());
            assertThat(b.getOwner().getId()).as(as).isEqualTo(g.ownerId());
            assertThat(b.getDueDate()).as(as).isNull();
            assertThat(b.getPercentComplete()).as(as).isEqualTo(g.percentComplete());
            assertThat(b.getAttachments().size()).as(as).isEqualTo(g.attachments());
            assertThat(b.getOpenDate()).as(as + " openDate (startup time, not in the seed)").isNotNull();
        }
    }

    @Test
    void nextIdsMatchTheLegacySequences() {
        Map<String, Integer> actual = Map.of(
                "bug", bugs.save(new Bug(), null).getId(),
                "person", people.save(new Person()).getId(),
                "component", saveComponent());

        assertThat(actual).isEqualTo(seed.nextIds());
    }

    @Test
    void theApiListsTheSeedBugs() {
        loginAsScooby();

        // Cells: id, opened, description, component, priority, status, owner
        List<List<String>> expected = seed.bugs().stream().map(b -> List.of(
                String.valueOf(b.id()), b.shortDescription(), seed.componentOf(b).name(),
                b.priority(), b.status(), seed.ownerOf(b).username())).collect(Collectors.toList());
        List<List<String>> shown = bugListRows().stream()
                .map(r -> List.of(r.get(0), r.get(2), r.get(3), r.get(4), r.get(5), r.get(6)))
                .collect(Collectors.toList());

        assertThat(shown).isEqualTo(expected);
    }

    @Test
    void theApiListsTheSeedPeopleAndComponentsAndNoPassword() {
        loginAsScooby();
        Page people = web.get("/api/v1/people");
        Page components = web.get("/api/v1/components");

        assertThat(JSON.readTree(people.body()).findValuesAsString("username")).containsExactlyElementsOf(
                seed.people().stream().map(GoldenSeed.Person::username).collect(Collectors.toList()));
        assertThat(JSON.readTree(components.body()).findValuesAsString("name")).containsExactlyElementsOf(
                seed.components().stream().map(GoldenSeed.Component::name).collect(Collectors.toList()));
        assertThat(people.body()).as("no password leaves the server").doesNotContain("password");
    }

    private int saveComponent() {
        Component c = new Component("next");
        components.saveAndDelete(List.of(c), null);
        return c.getId();
    }

    /** HTML collapses runs of spaces when rendered as text. */
    private static String collapse(String s) {
        return s.replaceAll("\\s+", " ");
    }
}
