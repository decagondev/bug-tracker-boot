package com.legacytonew.bugzooky.bugs.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.bugs.application.port.BugRepositoryContract;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

/**
 * The JPA adapter (W5.S2, ADR-015) passes the same contract as the in-memory one, on H2; and an
 * attachment's contents are read only when asked for (W5.S3, ADR-006).
 */
@SpringBootTest(properties = "bugzooky.storage=jpa")
@ActiveProfiles(TestResetController.PROFILE)
class JpaBugRepositoryTest extends BugRepositoryContract {

    @Autowired
    BugRepository stored;

    @Autowired
    JdbcClient jdbc;

    @Override
    protected BugRepository newRepository() {
        stored.deleteAll();
        return stored;
    }

    private int savedWithAFile() {
        Bug bug = newEntity("With a file");
        Attachment file = new Attachment();
        file.setName("notes.txt");
        file.setContentType("text/plain");
        file.setData("contents".getBytes());
        file.setSize(8);
        bug.addAttachment(file);
        return stored.save(bug).getId();
    }

    @Test
    void aListingReadsNoAttachmentContents() {
        int id = savedWithAFile();
        jdbc.sql("DELETE FROM attachment_content").update();

        Bug listed = stored.findAll().getFirst();

        assertThat(listed.getId()).isEqualTo(id);
        assertThat(listed.getAttachments()).singleElement().satisfies(a -> {
            assertThat(a.getName()).isEqualTo("notes.txt");
            assertThat(a.getSize()).isEqualTo(8);
        });
    }

    @Test
    void contentsAreReadWhenAskedFor() {
        int id = savedWithAFile();
        Attachment file = stored.findById(id).orElseThrow().getAttachments().getFirst();

        assertThat(file.getData()).isEqualTo("contents".getBytes());
        assertThat(file.getPreview()).isEqualTo("contents");
    }

    @Test
    void aFileIsReadOnceThenKept() {
        int id = savedWithAFile();
        Attachment file = stored.findById(id).orElseThrow().getAttachments().getFirst();
        file.getPreview();
        jdbc.sql("DELETE FROM attachment_content").update();

        assertThat(file.getData()).as("the download after the preview reads no more").isEqualTo("contents".getBytes());
    }

    @Test
    void missingContentsAreAnErrorNotAnEmptyFile() {
        int id = savedWithAFile();
        Attachment file = stored.findById(id).orElseThrow().getAttachments().getFirst();
        jdbc.sql("DELETE FROM attachment_content").update();

        assertThatThrownBy(file::getData).isInstanceOf(IllegalStateException.class).hasMessageContaining("notes.txt");
    }

    @Test
    void savingABugAgainLeavesItsFilesContentsAlone() {
        int id = savedWithAFile();
        Bug found = stored.findById(id).orElseThrow();
        found.setShortDescription("Renamed");
        stored.save(found);

        assertThat(jdbc.sql("SELECT COUNT(*) FROM attachment_content").query(Integer.class).single()).isEqualTo(1);
        assertThat(stored.findById(id).orElseThrow().getAttachments().getFirst().getData())
                .isEqualTo("contents".getBytes());
    }

    @Test
    void aResetForgetsTheContentsToo() {
        savedWithAFile();
        stored.deleteAll();

        assertThat(jdbc.sql("SELECT COUNT(*) FROM attachment_content").query(Integer.class).single()).isZero();
    }
}
