package com.legacytonew.bugzooky.bugs.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.domain.Person;
import org.junit.jupiter.api.Test;

class BugTest {

    @Test
    void holdsEveryFieldTheBugFormEdits() {
        Component component = new Component("Component 1");
        Person owner = new Person("velma", "pw", "Velma", "Dinkly", "v@example.test");
        Date opened = new Date(0);
        Date due = new Date(86_400_000L);
        Bug bug = new Bug();
        bug.setId(3);
        bug.setOpenDate(opened);
        bug.setShortDescription("short");
        bug.setLongDescription("long");
        bug.setComponent(component);
        bug.setPriority(Priority.Low);
        bug.setStatus(Status.Closed);
        bug.setOwner(owner);
        bug.setDueDate(due);
        bug.setPercentComplete(0.5f);
        Date changed = new Date(172_800_000L);
        bug.setUpdatedDate(changed);
        bug.setReporter(owner);

        assertThat(bug.getUpdatedDate()).isSameAs(changed);
        assertThat(bug.getReporter()).isSameAs(owner);
        assertThat(bug.getId()).isEqualTo(3);
        assertThat(bug.getOpenDate()).isSameAs(opened);
        assertThat(bug.getShortDescription()).isEqualTo("short");
        assertThat(bug.getLongDescription()).isEqualTo("long");
        assertThat(bug.getComponent()).isSameAs(component);
        assertThat(bug.getPriority()).isEqualTo(Priority.Low);
        assertThat(bug.getStatus()).isEqualTo(Status.Closed);
        assertThat(bug.getOwner()).isSameAs(owner);
        assertThat(bug.getDueDate()).isSameAs(due);
        assertThat(bug.getPercentComplete()).isEqualTo(0.5f);
        assertThat(bug).hasToString("Bug 3 'short'");
    }

    @Test
    void theEnumsKeepTheLegacyNamesAndOrderThatThePagesShow() {
        assertThat(Status.values()).extracting(Enum::name).containsExactly("New", "Assigned", "Resolved", "Closed");
        assertThat(Priority.values()).extracting(Enum::name)
                .containsExactly("Blocker", "Critical", "High", "Medium", "Low", "Trivial");
    }

    @Test
    void attachmentsKeepTheirOrderAndCanOnlyBeAddedThroughTheBug() {
        Bug bug = new Bug();
        Attachment first = attachment("a.txt", "text/plain", "hello");
        Attachment second = attachment("b.png", "image/png", "PNG");
        bug.addAttachment(first);
        bug.addAttachment(second);

        assertThat(bug.getAttachments()).containsExactly(first, second);
        assertThatThrownBy(() -> bug.getAttachments().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> bug.addAttachment(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void theAttachmentPreviewIsTheFirstThirtyBytesOfTextOrBinaryFile() {
        Attachment longText = attachment("notes.txt", "text/plain", "0123456789".repeat(4));
        Attachment shortText = attachment("hi.txt", "text/html", "hi");
        Attachment image = attachment("shot.png", "image/png", "\u0089PNG");
        Attachment noType = attachment("mystery", null, "data");
        Attachment noData = attachment("empty.txt", "text/plain", null);

        assertThat(longText.getPreview()).isEqualTo("012345678901234567890123456789");
        assertThat(shortText.getPreview()).isEqualTo("hi");
        assertThat(image.getPreview()).isEqualTo("[Binary File]");
        assertThatThrownBy(noType::getPreview).as("as the legacy rule does").isInstanceOf(NullPointerException.class);
        assertThatThrownBy(noData::getPreview).as("as the legacy rule does").isInstanceOf(NullPointerException.class);
        assertThat(List.of(longText.getName(), longText.getContentType())).containsExactly("notes.txt", "text/plain");
        assertThat(longText.getSize()).isEqualTo(40);
    }

    @Test
    void equalityIsByIdOnceSaved() {
        Bug a = new Bug();
        a.setId(1);
        Bug b = new Bug();
        b.setId(1);
        Bug unsaved = new Bug();

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
        assertThat(unsaved).isEqualTo(unsaved).isNotEqualTo(new Bug()).isNotEqualTo(a);
    }

    private static Attachment attachment(String name, String type, String content) {
        Attachment a = new Attachment();
        a.setName(name);
        a.setContentType(type);
        if (content != null) {
            byte[] data = content.getBytes(StandardCharsets.UTF_8);
            a.setData(data);
            a.setSize(data.length);
        }
        assertThat(a.getData()).isEqualTo(content == null ? null : content.getBytes(StandardCharsets.UTF_8));
        return a;
    }

    @Test
    void aSavedBugHashesByItsIdSoBugsSpreadInHashCollections() {
        Bug a = new Bug();
        a.setId(3);
        Bug b = new Bug();
        b.setId(4);

        assertThat(a.hashCode()).isNotEqualTo(b.hashCode());
        assertThat(new java.util.HashSet<>(java.util.List.of(a, b))).hasSize(2);
    }

    @Test
    void aBugIsNeverEqualToAnotherTypeOrNullAndHashesWhileUnsaved() {
        Bug saved = new Bug();
        saved.setId(1);
        Bug unsaved = new Bug();

        assertThat(saved.equals("1")).isFalse();
        assertThat(saved.equals(Integer.valueOf(1))).isFalse();
        assertThat(saved.equals(null)).isFalse();
        assertThat(unsaved.hashCode()).as("no id yet, so it hashes as itself").isEqualTo(System.identityHashCode(unsaved));
        assertThat(unsaved).isEqualTo(unsaved);
    }
}
