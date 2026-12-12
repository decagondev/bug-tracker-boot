package com.legacytonew.bugzooky.components.application.port;

import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.shared.DeletableRepositoryContract;

/** The contract every {@link ComponentRepository} must pass; a component is just a name. */
public abstract class ComponentRepositoryContract extends DeletableRepositoryContract<Component, ComponentRepository> {

    @Override protected Component newEntity(String label) { return new Component(label); }
    @Override protected String labelOf(Component c) { return c.getName(); }
    @Override protected void relabel(Component c, String label) { c.setName(label); }
    @Override protected void setId(Component c, int id) { c.setId(id); }
    @Override protected Integer idOf(Component c) { return c.getId(); }
    @Override protected Component save(Component c) { return repository.save(c); }
    @Override protected Optional<Component> findById(int id) { return repository.findById(id); }
    @Override protected List<Component> findAll() { return repository.findAll(); }
    @Override protected void deleteAll() { repository.deleteAll(); }
    @Override protected void deleteById(int id) { repository.deleteById(id); }
    @Override protected Optional<Component> findEvenIfDeleted(int id) { return repository.findEvenIfDeleted(id); }
}
