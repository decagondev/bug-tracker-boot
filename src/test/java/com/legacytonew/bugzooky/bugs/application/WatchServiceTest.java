package com.legacytonew.bugzooky.bugs.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.adapter.InMemoryCommentStore;
import com.legacytonew.bugzooky.bugs.adapter.InMemoryWatchStore;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.SeededModules;
import java.util.List;
import org.junit.jupiter.api.Test;

/** W22.S1 (ADR-024): who watches a bug, worked out from the bug and each person's own choice. */
class WatchServiceTest {

    private final SeededModules seeded = new SeededModules();
    private final CommentService comments = new CommentService(new InMemoryCommentStore(), seeded.clock);
    private final WatchService watching = new WatchService(new InMemoryWatchStore(), comments, seeded.people);

    private Person person(int id) {
        return seeded.people.find(id).orElseThrow();
    }

    private List<String> watchers(Bug bug) {
        return watching.watchers(bug).stream().map(Person::getUsername).toList();
    }

    @Test
    void theReporterTheOwnerAndCommentersWatchByIdEachOnce() {
        Bug bug = seeded.bugs.find(2).orElseThrow();
        bug.setReporter(person(4));
        comments.add(2, person(5), "One");
        comments.add(2, person(4), "Two");
        comments.add(3, person(0), "Another bug's");

        assertThat(watchers(bug)).containsExactly("shaggy", "velma", "fred");
    }

    @Test
    void aBugWithNoOwnerNorReporterHasOnlyItsCommentersAndChoosers() {
        Bug bug = seeded.bugs.find(2).orElseThrow();
        bug.setOwner(null);

        assertThat(watchers(bug)).isEmpty();
        watching.choose(2, person(3), true);
        assertThat(watchers(bug)).containsExactly("daphne");
    }

    @Test
    void aChoiceToStopHoldsForTheOwnerAndAChoiceToWatchAddsAnyone() {
        Bug bug = seeded.bugs.find(2).orElseThrow();

        watching.choose(2, person(1), false);
        watching.choose(2, person(0), true);

        assertThat(watchers(bug)).containsExactly("scooby");
        watching.choose(2, person(1), true);
        assertThat(watchers(bug)).containsExactly("scooby", "shaggy");
    }

    @Test
    void someoneDeletedNoLongerWatches() {
        Bug bug = seeded.bugs.find(2).orElseThrow();
        seeded.people.saveAndDelete(List.of(), new int[] {1});

        assertThat(watchers(bug)).isEmpty();
    }
}
