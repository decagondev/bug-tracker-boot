package com.legacytonew.bugzooky.components.adapter;

import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.components.application.port.ComponentRepository;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.shared.SequencedStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Components in memory, lost on restart like the legacy app's (BHV-046, until DEV-006). */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryComponentRepository implements ComponentRepository {

    private final SequencedStore<Component> store = new SequencedStore<>(Component::getId, Component::setId);

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public Optional<Component> findById(int id) {
        return store.find(id);
    }

    @Override
    public Optional<Component> findEvenIfDeleted(int id) {
        return store.findEvenIfDeleted(id);
    }

    @Override
    public List<Component> findAll() {
        return store.all();
    }

    @Override
    public Component save(Component component) {
        return store.save(component);
    }

    @Override
    public void deleteById(int id) {
        store.delete(id);
    }
}
