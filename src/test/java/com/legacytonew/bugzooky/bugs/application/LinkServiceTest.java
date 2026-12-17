package com.legacytonew.bugzooky.bugs.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.adapter.InMemoryHistoryStore;
import com.legacytonew.bugzooky.bugs.adapter.InMemoryLinkStore;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.BugChange;
import com.legacytonew.bugzooky.bugs.domain.FieldChange;
import com.legacytonew.bugzooky.bugs.domain.Link;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.SeededModules;
import java.util.List;
import org.junit.jupiter.api.Test;

/** W21.S4 (ADR-023): links seen from each side, recorded, and a duplicate closed as a save closes it. */
class LinkServiceTest {

    private final SeededModules seeded = new SeededModules();
    private final BugService bugs = seeded.bugs;
    private final HistoryService history = new HistoryService(new InMemoryHistoryStore(), seeded.clock);
    private final LinkService links = new LinkService(new InMemoryLinkStore(), bugs, history);
    private final Person velma = new Person("velma", "pw", "Velma", "Dinkly", "v@example.test");

    private List<String> seen(int bug) {
        return links.of(bug).stream().map(s -> s.kind() + " #" + s.other()).toList();
    }

    @Test
    void listsABugsLinksByKindThenTheOtherBug() {
        links.add(1, Link.Kind.relatedTo, 3, velma);
        links.add(1, Link.Kind.blocks, 4, velma);
        links.add(1, Link.Kind.blocks, 2, velma);
        links.add(0, Link.Kind.blocks, 1, velma);

        assertThat(seen(1)).containsExactly("blocks #2", "blocks #4", "blockedBy #0", "relatedTo #3");
        assertThat(seen(2)).containsExactly("blockedBy #1");
        assertThat(links.linked(1, 4)).isTrue();
        assertThat(links.linked(4, 1)).isTrue();
        assertThat(links.linked(2, 4)).isFalse();
    }

    @Test
    void addingRecordsItAndADuplicateIsClosedOnce() {
        Bug three = bugs.find(3).orElseThrow();
        int version = three.getVersion();

        LinkService.Seen added = links.add(3, Link.Kind.duplicateOf, 2, velma);

        assertThat(added.kind()).isEqualTo(Link.Kind.duplicateOf);
        assertThat(added.other()).isEqualTo(2);
        Bug closed = bugs.find(3).orElseThrow();
        assertThat(closed.getStatus()).isEqualTo(Status.Closed);
        assertThat(closed.getVersion()).isEqualTo(version + 1);
        assertThat(history.of(3)).extracting(BugChange::changes).containsExactly(
                List.of(new FieldChange("link", null, "Duplicate of #2")),
                List.of(new FieldChange("status", "New", "Closed")));
        assertThat(history.of(3).get(0).author()).isSameAs(velma);
        assertThat(links.duplicateOf(3)).contains(2);
        assertThat(links.duplicateOf(2)).isEmpty();
    }

    @Test
    void aBugSaidToDuplicateThisOneIsTheOneClosed() {
        links.add(2, Link.Kind.duplicatedBy, 3, velma);

        assertThat(bugs.find(3).orElseThrow().getStatus()).isEqualTo(Status.Closed);
        assertThat(bugs.find(2).orElseThrow().getStatus()).isEqualTo(Status.New);
        assertThat(links.duplicateOf(3)).contains(2);
        assertThat(history.of(3)).extracting(BugChange::changes)
                .containsExactly(List.of(new FieldChange("status", "New", "Closed")));
    }

    @Test
    void aBugClosedAlreadyIsLeftAsItIs() {
        links.add(3, Link.Kind.duplicateOf, 2, velma);
        int version = bugs.find(3).orElseThrow().getVersion();

        links.add(3, Link.Kind.relatedTo, 4, velma);
        links.add(1, Link.Kind.duplicatedBy, 3, velma);

        assertThat(bugs.find(3).orElseThrow().getVersion()).isEqualTo(version);
    }

    @Test
    void namesTheOpenBugsThatBlockEachBugInOrder() {
        links.add(4, Link.Kind.blocks, 2, velma);
        links.add(1, Link.Kind.blocks, 2, velma);
        links.add(2, Link.Kind.blockedBy, 3, velma);
        links.add(0, Link.Kind.relatedTo, 2, velma);
        Bug resolved = bugs.find(3).orElseThrow();
        resolved.setStatus(Status.Resolved);
        bugs.save(resolved, null);
        links.add(3, Link.Kind.blocks, 0, velma);
        links.add(4, Link.Kind.duplicateOf, 0, velma);

        assertThat(links.openBlockersByBug()).containsExactly(java.util.Map.entry(2, List.of(1)));
    }

    @Test
    void aRelationIsNoBlockAndOnlyADuplicateLinkFromThisSideMakesItADuplicate() {
        links.add(1, Link.Kind.relatedTo, 2, velma);
        links.add(4, Link.Kind.blocks, 2, velma);
        links.add(3, Link.Kind.blocks, 1, velma);

        assertThat(links.openBlockersByBug()).containsExactly(java.util.Map.entry(1, List.of(3)),
                java.util.Map.entry(2, List.of(4)));
        assertThat(links.duplicateOf(3)).isEmpty();
        assertThat(links.duplicateOf(1)).isEmpty();
    }

    @Test
    void removesOnlyTheLinkNamed() {
        links.add(1, Link.Kind.blocks, 2, velma);
        int second = links.add(1, Link.Kind.relatedTo, 3, velma).id();

        assertThat(links.remove(1, second, velma)).isTrue();

        assertThat(seen(1)).containsExactly("blocks #2");
        assertThat(history.of(1).getLast().changes())
                .containsExactly(new FieldChange("link", "Related to #3", null));
    }

    @Test
    void removingRecordsItOnTheBugItWasRemovedFrom() {
        int id = links.add(1, Link.Kind.blocks, 2, velma).id();

        assertThat(links.remove(2, id, velma)).isTrue();
        assertThat(links.remove(2, id, velma)).isFalse();

        assertThat(seen(1)).isEmpty();
        assertThat(history.of(2)).extracting(BugChange::changes)
                .containsExactly(List.of(new FieldChange("link", "Blocked by #1", null)));
    }
}
