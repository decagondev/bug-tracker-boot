package com.legacytonew.bugzooky.bugs.adapter;

import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.ConcurrentEditException;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import com.legacytonew.bugzooky.shared.SequencedStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Bugs in memory, lost on restart like the legacy app's (BHV-046, until DEV-006). */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryBugRepository implements BugRepository {

    private final SequencedStore<Bug> store = new SequencedStore<>(Bug::getId, Bug::setId);
    /** Each stored bug's version, apart from the objects, which the pages share and change (W5.S5). */
    private final Map<Integer, Integer> versions = new HashMap<>();

    @Override
    public synchronized void deleteAll() {
        store.clear();
        versions.clear();
    }

    @Override
    public Optional<Bug> findById(int id) {
        return store.find(id);
    }

    @Override
    public List<Bug> findAll() {
        return store.all();
    }

    @Override
    public synchronized Bug save(Bug bug) {
        Integer current = bug.getId() == null ? null : versions.get(bug.getId());
        if (current != null && bug.getVersion() != null && !current.equals(bug.getVersion())) {
            throw new ConcurrentEditException(bug.getId());
        }
        store.save(bug);
        // W19.S1: every save here counts as a change, as it moves the version on; a new bug's last change is its
        // filing.
        bug.setUpdatedDate(current == null && bug.getOpenDate() != null ? new Date(bug.getOpenDate().getTime())
                : new Date());
        int next = current == null ? 0 : current + 1;
        bug.setVersion(next);
        versions.put(bug.getId(), next);
        return bug;
    }
}
