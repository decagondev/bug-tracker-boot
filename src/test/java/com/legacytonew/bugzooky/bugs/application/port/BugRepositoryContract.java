package com.legacytonew.bugzooky.bugs.application.port;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.ConcurrentEditException;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.shared.RepositoryContract;
import org.junit.jupiter.api.Test;

/** The contract every {@link BugRepository} must pass. Bugs are never deleted one by one. */
public abstract class BugRepositoryContract extends RepositoryContract<Bug, BugRepository> {

    @Override protected Bug newEntity(String label) {
        Bug bug = new Bug();
        bug.setShortDescription(label);
        return bug;
    }
    @Override protected String labelOf(Bug b) { return b.getShortDescription(); }
    @Override protected void relabel(Bug b, String label) { b.setShortDescription(label); }
    @Override protected void setId(Bug b, int id) { b.setId(id); }
    @Override protected Integer idOf(Bug b) { return b.getId(); }
    @Override protected Bug save(Bug b) { return repository.save(b); }
    @Override protected Optional<Bug> findById(int id) { return repository.findById(id); }
    @Override protected List<Bug> findAll() { return repository.findAll(); }
    @Override protected void deleteAll() { repository.deleteAll(); }

    @Test
    void everyFieldIsKept() {
        Component component = new Component("Component 3");
        component.setId(30_003); // never saved: a bug keeps naming what no store knows
        Person owner = new Person("velma", "pw", "Velma", "Dinkley", "v@example.test");
        owner.setId(40_004);
        Bug bug = newEntity("Short");
        bug.setLongDescription("Long description");
        bug.setOpenDate(new Date(1_000_000L));
        bug.setDueDate(new Date(2_000_000L));
        bug.setPriority(Priority.Critical);
        bug.setStatus(Status.Assigned);
        bug.setPercentComplete(0.5f);
        bug.setComponent(component);
        bug.setOwner(owner);

        int id = save(bug).getId();

        assertThat(repository.findById(id)).hasValueSatisfying(b -> {
            assertThat(b.getShortDescription()).isEqualTo("Short");
            assertThat(b.getLongDescription()).isEqualTo("Long description");
            assertThat(b.getOpenDate()).isEqualTo(new Date(1_000_000L));
            assertThat(b.getDueDate()).isEqualTo(new Date(2_000_000L));
            assertThat(b.getPriority()).isEqualTo(Priority.Critical);
            assertThat(b.getStatus()).isEqualTo(Status.Assigned);
            assertThat(b.getPercentComplete()).isEqualTo(0.5f);
            assertThat(b.getComponent().getId()).isEqualTo(30_003);
            assertThat(b.getOwner().getId()).isEqualTo(40_004);
        });
    }

    @Test
    void emptyFieldsStayEmpty() {
        int id = save(newEntity("Bare")).getId();

        assertThat(repository.findById(id)).hasValueSatisfying(b -> {
            assertThat(b.getComponent()).as("a bug can have no component (BHV-052)").isNull();
            assertThat(b.getOwner()).as("or no owner (BHV-052)").isNull();
            assertThat(b.getStatus()).as("or no status (BUG-022)").isNull();
            assertThat(b.getPriority()).isNull();
            assertThat(b.getDueDate()).isNull();
            assertThat(b.getPercentComplete()).isNull();
            assertThat(b.getAttachments()).isEmpty();
        });
    }

    @Test
    void attachmentsAreKeptInTheOrderTheyWereAdded() {
        Bug bug = newEntity("With files");
        bug.addAttachment(attachment("first.txt", "text/plain", "one"));
        bug.addAttachment(attachment("second.bin", null, "two"));
        int id = save(bug).getId();

        Bug found = repository.findById(id).orElseThrow();
        found.addAttachment(attachment("third.txt", "text/plain", "three"));
        save(found);

        assertThat(repository.findById(id).orElseThrow().getAttachments()).satisfiesExactly(
                a -> {
                    assertThat(a.getName()).isEqualTo("first.txt");
                    assertThat(a.getContentType()).isEqualTo("text/plain");
                    assertThat(a.getData()).isEqualTo("one".getBytes());
                    assertThat(a.getSize()).isEqualTo(3);
                },
                a -> assertThat(a.getContentType()).as("a missing content type is kept as missing").isNull(),
                a -> assertThat(a.getName()).isEqualTo("third.txt"));
    }

    @Test
    void aFileCopiedFromAnotherBugIsKeptOnBoth() {
        Bug first = newEntity("First");
        first.addAttachment(attachment("shared.txt", "text/plain", "shared"));
        int firstId = save(first).getId();
        Bug second = newEntity("Second");
        second.addAttachment(repository.findById(firstId).orElseThrow().getAttachments().getFirst());
        int secondId = save(second).getId();

        assertThat(repository.findById(secondId).orElseThrow().getAttachments().getFirst().getData())
                .isEqualTo("shared".getBytes());
        assertThat(repository.findById(firstId).orElseThrow().getAttachments().getFirst().getData())
                .isEqualTo("shared".getBytes());
    }

    /** A second copy of a stored bug, as another user's form would post it (W5.S5). */
    private static Bug copyOf(Bug stored, String label) {
        Bug copy = new Bug();
        copy.setId(stored.getId());
        copy.setVersion(stored.getVersion());
        copy.setShortDescription(label);
        return copy;
    }

    @Test
    void everySaveCountsUpTheVersion() {
        Bug bug = save(newEntity("v"));
        assertThat(bug.getVersion()).as("a new bug").isZero();
        int id = bug.getId();
        Bug again = save(copyOf(repository.findById(id).orElseThrow(), "v2"));

        assertThat(again.getVersion()).isEqualTo(1);
        assertThat(repository.findById(id).orElseThrow().getVersion()).isEqualTo(1);
    }

    @Test
    void aSaveOfAnOlderVersionIsRefusedAndChangesNothing() {
        int id = save(newEntity("Original")).getId();
        Bug stale = copyOf(repository.findById(id).orElseThrow(), "Stale");
        save(copyOf(repository.findById(id).orElseThrow(), "Saved first"));

        assertThatThrownBy(() -> save(stale)).isInstanceOf(ConcurrentEditException.class)
                .hasMessageContaining(String.valueOf(id));
        Bug stored = repository.findById(id).orElseThrow();
        assertThat(stored.getShortDescription()).isEqualTo("Saved first");
        assertThat(stored.getVersion()).isEqualTo(1);
    }

    @Test
    void aSaveWithNoVersionIsNotChecked() {
        int id = save(newEntity("Original")).getId();
        save(copyOf(repository.findById(id).orElseThrow(), "Saved first"));
        Bug unversioned = copyOf(repository.findById(id).orElseThrow(), "No version");
        unversioned.setVersion(null);

        assertThat(save(unversioned).getVersion()).isEqualTo(2);
        assertThat(repository.findById(id).orElseThrow().getShortDescription()).isEqualTo("No version");
    }

    private static Attachment attachment(String name, String type, String content) {
        Attachment a = new Attachment();
        a.setName(name);
        a.setContentType(type);
        a.setData(content.getBytes());
        a.setSize(content.length());
        return a;
    }
}
