package com.legacytonew.bugzooky.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.sourceforge.stripes.examples.bugzooky.biz.Attachment;
import net.sourceforge.stripes.examples.bugzooky.biz.Bug;
import net.sourceforge.stripes.examples.bugzooky.biz.Person;
import net.sourceforge.stripes.examples.bugzooky.biz.Status;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Unit tests for the snapshot/restore mechanics, using a stand-in for a legacy static manager. */
class LegacyStateSnapshotTest {

    /** Shaped like the legacy managers: static id sequence and static maps filled at startup. */
    static class FakeManager {
        static int idSequence;
        static Map<Integer, Person> people;
        static Map<Integer, Bug> bugs;
    }

    static class UnknownTypeHolder {
        static Object something = new StringBuilder("not copyable");
    }

    private Person fred;

    @BeforeEach
    void seed() {
        fred = new Person();
        fred.setId(0);
        fred.setUsername("fred");
        Bug bug = new Bug();
        bug.setId(0);
        bug.setShortDescription("seed bug");
        bug.setOpenDate(new Date(0));
        bug.setStatus(Status.New);
        bug.setOwner(fred);
        Attachment a = new Attachment();
        a.setName("a.txt");
        a.setData(new byte[] {1, 2, 3});
        List<Attachment> attachments = new ArrayList<>();
        attachments.add(a);
        bug.setAttachments(attachments);

        FakeManager.idSequence = 1;
        FakeManager.people = new TreeMap<>(Map.of(0, fred));
        FakeManager.bugs = new TreeMap<>(Map.of(0, bug));
    }

    @Test
    void restoreUndoesChangesToObjectsMapsAndCounters() {
        LegacyStateSnapshot snapshot = LegacyStateSnapshot.capture(FakeManager.class);

        fred.setUsername("changed");
        Bug bug0 = FakeManager.bugs.get(0);
        bug0.setStatus(Status.Closed);
        bug0.getOpenDate().setTime(999);
        bug0.getAttachments().get(0).getData()[0] = 42;
        FakeManager.bugs.put(1, new Bug());
        FakeManager.idSequence = 7;

        snapshot.restore();

        assertThat(FakeManager.idSequence).isEqualTo(1);
        assertThat(FakeManager.bugs).containsOnlyKeys(0);
        Bug restored = FakeManager.bugs.get(0);
        assertThat(restored.getStatus()).isEqualTo(Status.New);
        assertThat(restored.getOpenDate().getTime()).isZero();
        assertThat(restored.getAttachments().get(0).getData()).containsExactly(1, 2, 3);
        assertThat(FakeManager.people.get(0).getUsername()).isEqualTo("fred");
    }

    @Test
    void sharedReferencesStayShared() {
        LegacyStateSnapshot snapshot = LegacyStateSnapshot.capture(FakeManager.class);
        snapshot.restore();

        assertThat(FakeManager.bugs.get(0).getOwner()).isSameAs(FakeManager.people.get(0));
    }

    @Test
    void eachRestoreGivesFreshObjects() {
        LegacyStateSnapshot snapshot = LegacyStateSnapshot.capture(FakeManager.class);
        snapshot.restore();
        Bug first = FakeManager.bugs.get(0);
        first.setShortDescription("changed after first restore");

        snapshot.restore();

        assertThat(FakeManager.bugs.get(0)).isNotSameAs(first);
        assertThat(FakeManager.bugs.get(0).getShortDescription()).isEqualTo("seed bug");
    }

    @Test
    void restoreKeepsTheSameMapInstance() {
        Map<Integer, Bug> mapBefore = FakeManager.bugs;
        LegacyStateSnapshot.capture(FakeManager.class).restore();

        assertThat(FakeManager.bugs).isSameAs(mapBefore);
    }

    @Test
    void refusesTypesItCannotCopySafely() {
        assertThatThrownBy(() -> LegacyStateSnapshot.capture(UnknownTypeHolder.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("java.lang.StringBuilder");
    }
}
