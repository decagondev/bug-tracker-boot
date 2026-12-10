package com.legacytonew.bugzooky.parity.oracle;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import net.sourceforge.stripes.examples.bugzooky.biz.Bug;
import net.sourceforge.stripes.examples.bugzooky.biz.BugManager;
import net.sourceforge.stripes.examples.bugzooky.biz.Component;
import net.sourceforge.stripes.examples.bugzooky.biz.ComponentManager;
import net.sourceforge.stripes.examples.bugzooky.biz.Person;
import net.sourceforge.stripes.examples.bugzooky.biz.PersonManager;
import org.junit.jupiter.api.Test;

/**
 * Proves seed.json is the app's real starting data, both inside the app (every field, via the legacy
 * managers) and on the pages users see. If the seed ever changes, this fails before any scenario does.
 */
class GoldenSeedTest extends BugzookyWebTest {

    private final GoldenSeed seed = GoldenSeed.load();

    @Test
    void componentsMatchTheLegacyManager() {
        List<Component> actual = new ComponentManager().getAllComponents();

        assertThat(actual).hasSameSizeAs(seed.components());
        for (Component c : actual) {
            assertThat(c.getName()).as("component " + c.getId()).isEqualTo(seed.component(c.getId()).name());
        }
    }

    @Test
    void peopleMatchTheLegacyManager() {
        List<Person> actual = new PersonManager().getAllPeople();

        assertThat(actual).hasSameSizeAs(seed.people());
        for (Person p : actual) {
            GoldenSeed.Person g = seed.person(p.getId());
            assertThat(List.of(p.getUsername(), p.getPassword(), p.getFirstName(), p.getLastName(), p.getEmail()))
                    .as("person " + p.getId())
                    .containsExactly(g.username(), g.password(), g.firstName(), g.lastName(), g.email());
        }
    }

    @Test
    void bugsMatchTheLegacyManager() {
        List<Bug> actual = new BugManager().getAllBugs();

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
            assertThat(b.getAttachments() == null ? 0 : b.getAttachments().size()).as(as).isEqualTo(g.attachments());
            assertThat(b.getOpenDate()).as(as + " openDate (startup time, not in the seed)").isNotNull();
        }
    }

    @Test
    void nextIdsMatchTheLegacySequences() throws Exception {
        Map<String, Integer> actual = Map.of(
                "bug", idSequence(BugManager.class),
                "person", idSequence(PersonManager.class),
                "component", idSequence(ComponentManager.class));

        assertThat(actual).isEqualTo(seed.nextIds());
    }

    @Test
    void bugListPageShowsTheSeed() {
        loginAsScooby();

        // Columns: id, opened, description, component, priority, status, owner, (edit link)
        List<List<String>> expected = seed.bugs().stream().map(b -> List.of(
                String.valueOf(b.id()), collapse(b.shortDescription()), seed.componentOf(b).name(),
                b.priority(), b.status(), seed.ownerOf(b).username())).collect(Collectors.toList());
        List<List<String>> shown = bugListRows().stream()
                .map(r -> List.of(r.get(0), r.get(2), r.get(3), r.get(4), r.get(5), r.get(6)))
                .collect(Collectors.toList());

        assertThat(shown).isEqualTo(expected);
    }

    @Test
    void adminPageShowsTheSeedPeopleAndComponents() {
        loginAsScooby();
        Page admin = web.get("/bugzooky/AdministerPeople.action");

        List<String> usernames = admin.doc().select("input[name~=^people\\[\\d+\\]\\.username$]").stream()
                .map(e -> e.attr("value")).filter(v -> !v.isEmpty()) // the blank "add" row
                .collect(Collectors.toList());
        List<String> components = admin.doc().select("input[name~=^components\\[\\d+\\]\\.name$]").stream()
                .map(e -> e.attr("value")).filter(v -> !v.isEmpty()) // the blank "add" row
                .collect(Collectors.toList());

        assertThat(usernames).containsExactlyElementsOf(
                seed.people().stream().map(GoldenSeed.Person::username).collect(Collectors.toList()));
        assertThat(components).containsExactlyElementsOf(
                seed.components().stream().map(GoldenSeed.Component::name).collect(Collectors.toList()));
        assertThat(admin.doc().select("input[type=password]")).as("the admin page never shows passwords").isEmpty();
    }

    private static int idSequence(Class<?> manager) throws ReflectiveOperationException {
        Field f = manager.getDeclaredField("idSequence");
        f.setAccessible(true);
        return f.getInt(null);
    }

    /** HTML collapses runs of spaces when rendered as text. */
    private static String collapse(String s) {
        return s.replaceAll("\\s+", " ");
    }
}
