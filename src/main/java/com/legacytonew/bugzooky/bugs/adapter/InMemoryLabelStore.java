package com.legacytonew.bugzooky.bugs.adapter;

import com.legacytonew.bugzooky.bugs.application.port.LabelStore;
import com.legacytonew.bugzooky.bugs.domain.Label;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/**
 * The labels in memory (W21.S1), with {@code bugzooky.storage=memory}, as the other in-memory stores. A label's
 * id is its place in the list, which keeps a deleted one's place empty, so ids aren't reused.
 */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryLabelStore implements LabelStore {

    private final List<Label> labels = new ArrayList<>();
    private final Map<Integer, Set<Integer>> bugLabels = new HashMap<>();

    @Override
    public synchronized List<Label> all() {
        return labels.stream().filter(java.util.Objects::nonNull).toList();
    }

    @Override
    public synchronized Label add(String name) {
        Label label = new Label(labels.size(), name);
        labels.add(label);
        return label;
    }

    @Override
    public synchronized Map<Integer, List<Label>> byBug() {
        Map<Integer, List<Label>> byBug = new HashMap<>();
        bugLabels.forEach((bug, ids) -> {
            if (!ids.isEmpty()) {
                byBug.put(bug, ids.stream().map(labels::get).toList());
            }
        });
        return byBug;
    }

    @Override
    public synchronized List<Label> of(int bugId) {
        return bugLabels.getOrDefault(bugId, Set.of()).stream().map(labels::get).toList();
    }

    @Override
    public synchronized void set(int bugId, Collection<Integer> labelIds) {
        bugLabels.put(bugId, new LinkedHashSet<>(labelIds));
    }

    @Override
    public synchronized void rename(int id, String name) {
        labels.set(id, new Label(id, name));
    }

    @Override
    public synchronized void delete(int id) {
        labels.set(id, null);
        bugLabels.values().forEach(ids -> ids.remove(id));
    }

    @Override
    public synchronized void deleteAll() {
        labels.clear();
        bugLabels.clear();
    }
}
