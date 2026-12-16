package com.legacytonew.bugzooky.bugs.application.port;

import com.legacytonew.bugzooky.bugs.domain.BugChange;
import com.legacytonew.bugzooky.bugs.domain.FieldChange;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Instant;
import java.util.List;

/** Where the changes saved to bugs are kept (W19.S5, ADR-022). */
public interface HistoryStore {

    /** Records a save that changed these fields of the bug, with the next id; the change as stored. */
    BugChange add(int bugId, Person author, Instant changedDate, List<FieldChange> changes);

    /** The bug's changes, oldest first. */
    List<BugChange> of(int bugId);

    /** Empties the store; ids start again from 0 (the test reset hook's fresh start). */
    void deleteAll();
}
