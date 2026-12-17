package com.legacytonew.bugzooky.bugs.application.port;

import com.legacytonew.bugzooky.bugs.domain.Link;
import java.util.List;

/** Where links between bugs are kept (W21.S4, ADR-023). */
public interface LinkStore {

    /** The links that join the bug to another, either way round, in no particular order. */
    List<Link> of(int bugId);

    /** Every link, in no particular order. */
    List<Link> all();

    /** Adds a link with the next id. */
    Link add(int bugId, int otherId, Link.Type type);

    /** Removes a link. */
    void delete(int id);

    /** Empties the store; ids start again from 0 (the test reset hook's fresh start). */
    void deleteAll();
}
