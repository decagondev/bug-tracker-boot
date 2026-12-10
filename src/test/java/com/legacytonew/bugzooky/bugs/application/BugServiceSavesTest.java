package com.legacytonew.bugzooky.bugs.application;

import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.util.List;

import com.legacytonew.bugzooky.bugs.adapter.InMemoryBugRepository;
import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.support.SeededModules;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Every change goes through {@link BugRepository#save}. The in-memory repository hands out the stored
 * object, so an edit shows even if nobody saves it; a database (Wave 5) keeps a copy, and an unsaved edit
 * would be lost. These tests watch the calls instead of the stored data (BUG-030).
 */
class BugServiceSavesTest {

    private final BugRepository repository = spy(new InMemoryBugRepository());
    private final BugService bugs = new BugService(repository, Clock.fixed(SeededModules.NOW, java.time.ZoneOffset.UTC));
    private Bug existing;

    @BeforeEach
    void oneStoredBug() {
        existing = new Bug();
        existing.setShortDescription("Stored");
        repository.save(existing);
        clearInvocations(repository);
    }

    @Test
    void BUG030_anEditedBugIsSaved() {
        existing.setShortDescription("Edited");

        bugs.save(existing, null);

        verify(repository).save(existing);
    }

    @Test
    void BUG030_aBugGivenAnAttachmentIsSaved() {
        bugs.save(existing, new Attachment());

        verify(repository).save(existing);
    }

    @Test
    void BUG030_everyBugInABulkEditIsSaved() {
        Bug added = new Bug();

        bugs.saveAll(List.of(existing, added));

        verify(repository).save(existing);
        verify(repository).save(added);
    }
}
