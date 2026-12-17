package com.legacytonew.bugzooky.bugs.adapter;

import com.legacytonew.bugzooky.bugs.application.port.WatchStore;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Watching choices in memory (W22.S1), with {@code bugzooky.storage=memory}, as the other in-memory stores. */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryWatchStore implements WatchStore {

    private final Map<Integer, Map<Integer, Boolean>> choices = new HashMap<>();

    @Override
    public synchronized Map<Integer, Boolean> choices(int bugId) {
        return Map.copyOf(choices.getOrDefault(bugId, Map.of()));
    }

    @Override
    public synchronized void choose(int bugId, int personId, boolean watching) {
        choices.computeIfAbsent(bugId, k -> new HashMap<>()).put(personId, watching);
    }

    @Override
    public synchronized void deleteAll() {
        choices.clear();
    }
}
