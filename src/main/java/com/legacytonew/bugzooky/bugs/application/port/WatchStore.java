package com.legacytonew.bugzooky.bugs.application.port;

import java.util.Map;

/** Where each person's choice to watch a bug, or to stop, is kept (W22.S1, ADR-024). */
public interface WatchStore {

    /** The choices made on the bug: each person's id, and whether they chose to watch it. */
    Map<Integer, Boolean> choices(int bugId);

    /** Keeps a person's choice on the bug, replacing any before it. */
    void choose(int bugId, int personId, boolean watching);

    /** Empties the store (the test reset hook's fresh start). */
    void deleteAll();
}
