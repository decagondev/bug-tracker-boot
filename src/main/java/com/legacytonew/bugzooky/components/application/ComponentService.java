package com.legacytonew.bugzooky.components.application;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.components.application.port.ComponentRepository;
import com.legacytonew.bugzooky.components.domain.Component;
import org.springframework.stereotype.Service;

/** The components module's public face: listing components and the admin page's save. */
@Service
public class ComponentService {

    private final ComponentRepository components;

    public ComponentService(ComponentRepository components) {
        this.components = components;
    }

    /** Every component, sorted by id. */
    public List<Component> findAll() {
        return components.findAll();
    }

    public Optional<Component> find(int id) {
        return components.findById(id);
    }

    /** The component a bug names, even if it was deleted since (BHV-040, W5.S2). */
    public Optional<Component> findEvenIfDeleted(int id) {
        return components.findEvenIfDeleted(id);
    }

    /**
     * The admin page's save (BHV-038): first every listed component is saved (new ones get
     * the next id), then the ticked ones are deleted. So a row that is edited and ticked is deleted,
     * and bugs keep pointing at deleted components (BHV-040). Unknown ids are ignored.
     */
    public void saveAndDelete(Collection<Component> changed, int[] deleteIds) {
        changed.forEach(components::save);
        if (deleteIds != null) {
            for (int id : deleteIds) {
                components.deleteById(id);
            }
        }
    }
}
