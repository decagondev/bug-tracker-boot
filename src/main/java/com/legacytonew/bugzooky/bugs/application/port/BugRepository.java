package com.legacytonew.bugzooky.bugs.application.port;

import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.bugs.domain.Bug;

/** Where bugs are kept. Private to the bugs module: others go through its service. */
public interface BugRepository {

    Optional<Bug> findById(int id);

    /** Every bug, sorted by id. */
    List<Bug> findAll();

    /** Inserts a bug without an id (giving it the next one) or replaces the one with its id. */
    Bug save(Bug bug);

    /** Removes every bug and starts the ids from 0 again (the test reset hook reseeds after it). */
    void deleteAll();
}
