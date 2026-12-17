package com.legacytonew.bugzooky.bugs.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.support.SeededModules;
import org.junit.jupiter.api.Test;

class BugServiceTest {

    private final SeededModules app = new SeededModules();
    private final BugService bugs = app.bugs;

    @Test
    void listsTheSeededBugsInIdOrder() {
        assertThat(bugs.findAll()).extracting(Bug::getId).containsExactly(0, 1, 2, 3, 4);
        assertThat(bugs.find(3)).hasValueSatisfying(b -> assertThat(b.getPriority()).isEqualTo(Priority.Critical));
        assertThat(bugs.find(5)).isEmpty();
    }

    @Test
    void searchAllGivesEveryMatchingBugInTheSearchsOrderNotAPage() {
        BugSearch newestFirstOnePerPage = new BugSearch(null, null, null, null, null, null, BugSort.id, true, 0, 1);

        assertThat(bugs.searchAll(newestFirstOnePerPage)).extracting(Bug::getId).containsExactly(4, 3, 2, 1, 0);
        assertThat(bugs.search(newestFirstOnePerPage).items()).extracting(Bug::getId).containsExactly(4);
    }

    @Test
    void aNewBugGetsTheNextIdAndOpensNow() {
        Bug bug = newBug("Fresh");

        Bug saved = bugs.save(bug, null);

        assertThat(saved).isSameAs(bug);
        assertThat(saved.getId()).isEqualTo(5);
        assertThat(saved.getOpenDate()).isEqualTo(Date.from(SeededModules.NOW));
        assertThat(saved.getAttachments()).isEmpty();
    }

    @Test
    void anEditedBugKeepsItsOpenDateAndId() {
        Bug existing = bugs.find(2).orElseThrow();
        Date opened = existing.getOpenDate();
        existing.setShortDescription("Edited");

        bugs.save(existing, null);

        assertThat(bugs.find(2)).hasValueSatisfying(b -> {
            assertThat(b.getShortDescription()).isEqualTo("Edited");
            assertThat(b.getOpenDate()).isSameAs(opened);
        });
        assertThat(bugs.findAll()).hasSize(5);
    }

    @Test
    void anUploadedFileIsAppendedToTheBugsAttachments() {
        Bug bug = bugs.find(0).orElseThrow();
        Attachment first = attachment("one.txt");
        Attachment second = attachment("two.txt");

        bugs.save(bug, first);
        bugs.save(bug, second);

        assertThat(bugs.find(0).orElseThrow().getAttachments()).containsExactly(first, second);
        assertThat(bugs.attachment(bug, 0)).containsSame(first);
        assertThat(bugs.attachment(bug, 1)).containsSame(second);
        assertThat(bugs.attachment(bug, 2)).isEmpty();
    }

    @Test
    void aPositionTheBugDoesNotHaveFindsNothing() {
        Bug bug = bugs.find(1).orElseThrow();

        assertThat(bugs.attachment(bug, 0)).isEmpty();
        assertThat(bugs.attachment(bug, -1)).isEmpty();
    }

    @Test
    void theBulkSaveSetsNoOpenDate() {
        Bug added = newBug("Bulk added");
        Bug edited = bugs.find(4).orElseThrow();
        edited.setPriority(Priority.Trivial);

        bugs.saveAll(List.of(added, edited));

        assertThat(added.getId()).isEqualTo(5);
        assertThat(added.getOpenDate()).as("BHV-036").isNull();
        assertThat(bugs.find(4)).hasValueSatisfying(b -> assertThat(b.getPriority()).isEqualTo(Priority.Trivial));
    }

    private static Bug newBug(String shortDescription) {
        Bug bug = new Bug();
        bug.setShortDescription(shortDescription);
        bug.setLongDescription("A long description of the problem.");
        return bug;
    }

    private static Attachment attachment(String name) {
        Attachment a = new Attachment();
        a.setName(name);
        a.setContentType("text/plain");
        a.setData(name.getBytes(StandardCharsets.UTF_8));
        a.setSize(a.getData().length);
        return a;
    }
}
