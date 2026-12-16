package com.legacytonew.bugzooky.bugs.adapter;

import com.legacytonew.bugzooky.bugs.application.port.HistoryStore;
import com.legacytonew.bugzooky.bugs.domain.BugChange;
import com.legacytonew.bugzooky.bugs.domain.FieldChange;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** The bugs' changes in memory (W19.S5), with {@code bugzooky.storage=memory}, as the other in-memory stores. */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryHistoryStore implements HistoryStore {

    private final List<BugChange> changes = new ArrayList<>();

    @Override
    public synchronized BugChange add(int bugId, Person author, Instant changedDate, List<FieldChange> fields) {
        BugChange change = new BugChange(changes.size(), bugId, author, changedDate, fields);
        changes.add(change);
        return change;
    }

    @Override
    public synchronized List<BugChange> of(int bugId) {
        return changes.stream().filter(c -> c.bugId() == bugId).toList();
    }

    @Override
    public synchronized void deleteAll() {
        changes.clear();
    }
}
