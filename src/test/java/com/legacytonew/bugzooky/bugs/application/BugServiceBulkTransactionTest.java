package com.legacytonew.bugzooky.bugs.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.ConcurrentEditException;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * W6.S5: the bulk save is one transaction. A bug saved by someone else between the check and the save
 * (the race the page and the API both check for first, DEV-036) stops the whole save: the rows before it
 * are not kept either.
 */
class BugServiceBulkTransactionTest extends BugzookyWebTest {

    @Autowired
    private BugService bugs;

    @Test
    void aConflictWhileSavingKeepsNoRow() {
        Bug added = new Bug();
        added.setShortDescription("Saved first, then undone");
        Bug edited = bugs.find(1).orElseThrow();
        edited.setShortDescription("Changed from an old copy");
        Bug meanwhile = bugs.find(1).orElseThrow(); // someone else saves bug 1 meanwhile
        meanwhile.setShortDescription("Someone else's change");
        bugs.save(meanwhile, null);
        Bug changedBefore = bugs.find(2).orElseThrow();
        changedBefore.setShortDescription("Also undone");

        assertThatThrownBy(() -> bugs.saveAll(List.of(added, changedBefore, edited)))
                .isInstanceOf(ConcurrentEditException.class);

        assertThat(bugs.findAll()).hasSize(5)
                .noneMatch(b -> "Saved first, then undone".equals(b.getShortDescription()))
                .noneMatch(b -> "Also undone".equals(b.getShortDescription()));
    }
}
