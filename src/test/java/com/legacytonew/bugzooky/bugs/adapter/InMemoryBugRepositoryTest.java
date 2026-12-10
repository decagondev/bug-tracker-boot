package com.legacytonew.bugzooky.bugs.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.bugs.application.port.BugRepositoryContract;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import org.junit.jupiter.api.Test;

class InMemoryBugRepositoryTest extends BugRepositoryContract {

    @Override
    protected BugRepository newRepository() {
        return new InMemoryBugRepository();
    }

    @Test
    void returnsTheStoredObjectItselfSoARejectedEditStillShows() {
        Bug bug = repository.save(newEntity("Before"));
        bug.setShortDescription("Edited but never saved");

        assertThat(repository.findById(bug.getId())).containsSame(bug);
        assertThat(repository.findAll().get(0).getShortDescription())
                .as("BUG-023: the legacy pages edit the stored bug before validation; kept until DEV-013")
                .isEqualTo("Edited but never saved");
    }
}
