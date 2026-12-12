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
    /**
     * Saves the bug and sets its version: 0 for a new bug, one more on every save (W5.S5). A bug carrying
     * an older version than the stored one is refused with {@code ConcurrentEditException} and nothing
     * changes; one carrying no version is not checked.
     */
    Bug save(Bug bug);

    /** Removes every bug and starts the ids from 0 again (the test reset hook reseeds after it). */
    void deleteAll();
}
