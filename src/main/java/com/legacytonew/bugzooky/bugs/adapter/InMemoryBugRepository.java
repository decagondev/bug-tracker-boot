package com.legacytonew.bugzooky.bugs.adapter;

import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.shared.SequencedStore;
import org.springframework.stereotype.Repository;

/** Bugs in memory, lost on restart like the legacy app's (BHV-046, until DEV-006). */
@Repository
public class InMemoryBugRepository implements BugRepository {

    private final SequencedStore<Bug> store = new SequencedStore<>(Bug::getId, Bug::setId);

    @Override
    public void deleteAll() {
        store.clear();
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
    public Bug save(Bug bug) {
        return store.save(bug);
    }
}
