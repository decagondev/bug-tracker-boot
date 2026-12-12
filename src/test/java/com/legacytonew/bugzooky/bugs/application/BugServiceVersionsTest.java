package com.legacytonew.bugzooky.bugs.application;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.legacytonew.bugzooky.bugs.adapter.InMemoryBugRepository;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.ConcurrentEditException;
import java.time.Clock;
import org.junit.jupiter.api.Test;

/** W5.S5 (DEV-036): a form opened before another save of its bug is refused; no version, no check. */
class BugServiceVersionsTest {

    private final BugService bugs = new BugService(new InMemoryBugRepository(), Clock.systemUTC());

    private Bug savedTwice() {
        bugs.save(new Bug(), null); // id 0, so the one checked has id 1
        Bug bug = bugs.save(new Bug(), null);
        return bugs.save(bug, null); // version 1
    }

    @Test
    void aFormFromAnOlderVersionIsRefusedNamingTheBug() {
        Bug stored = savedTwice();

        assertThatThrownBy(() -> bugs.checkUnchanged(stored, 0)).isInstanceOfSatisfying(ConcurrentEditException.class,
                e -> org.assertj.core.api.Assertions.assertThat(e.bugId()).isEqualTo(stored.getId()));
    }

    @Test
    void theCurrentVersionNoVersionOrANewBugPass() {
        Bug stored = savedTwice();

        assertThatCode(() -> bugs.checkUnchanged(stored, 1)).doesNotThrowAnyException();
        assertThatCode(() -> bugs.checkUnchanged(stored, null)).doesNotThrowAnyException();
        assertThatCode(() -> bugs.checkUnchanged(null, 3)).doesNotThrowAnyException();
    }
}
