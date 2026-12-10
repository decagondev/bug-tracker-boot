package com.legacytonew.bugzooky.components.application.port;

import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.components.domain.Component;

/** Where components are kept. Private to the components module: others go through its service. */
public interface ComponentRepository {

    Optional<Component> findById(int id);

    /** Every component, sorted by id. */
    List<Component> findAll();

    /** Inserts a component without an id (giving it the next one) or replaces the one with its id. */
    Component save(Component component);

    /** Removes the component; bugs keep pointing at it (BHV-040). Unknown ids are ignored. */
    void deleteById(int id);

    /** Removes every component and starts the ids from 0 again (the test reset hook reseeds after it). */
    void deleteAll();
}
