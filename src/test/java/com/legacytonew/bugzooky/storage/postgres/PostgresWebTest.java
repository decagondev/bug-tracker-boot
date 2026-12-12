package com.legacytonew.bugzooky.storage.postgres;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.support.PostgresContainer;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

/** The app on PostgreSQL (W5.S4): the migrations run, Hibernate accepts the schema, and the seed is there. */
@SpringBootTest(properties = "bugzooky.storage=jpa")
@ActiveProfiles(TestResetController.PROFILE)
@Import(PostgresContainer.class)
@Testcontainers(disabledWithoutDocker = true)
class PostgresWebTest {

    @Autowired
    BugService bugs;

    @Autowired
    TestResetController reset;

    @Test
    void theSeedIsReadBackWithItsComponentsAndOwners() {
        reset.reset();

        Bug first = bugs.find(0).orElseThrow();
        assertThat(first.getShortDescription()).isEqualTo("First ever bug in the system.");
        assertThat(first.getComponent().getName()).isEqualTo("Component 0");
        assertThat(first.getOwner().getUsername()).isEqualTo("daphne");
        assertThat(bugs.findAll()).hasSize(5);
    }

    @Test
    void aFileIsKeptAsBytes() {
        reset.reset();
        Bug bug = bugs.find(1).orElseThrow();
        Attachment file = new Attachment();
        file.setName("bytes.bin");
        file.setContentType("application/octet-stream");
        file.setData(new byte[] {0, (byte) 0xff, 7});
        file.setSize(3);
        bugs.save(bug, file);

        Attachment stored = bugs.find(1).orElseThrow().getAttachments().getFirst();
        assertThat(stored.getData()).containsExactly(0, (byte) 0xff, 7);
    }
}
