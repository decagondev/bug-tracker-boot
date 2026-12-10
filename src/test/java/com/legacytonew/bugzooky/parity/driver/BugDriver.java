package com.legacytonew.bugzooky.parity.driver;

import java.util.List;

/** The bug list and the single-bug form. */
public interface BugDriver extends ParityDriver {

    /** The bug list as shown, in display order. */
    List<BugRow> list();

    /** The edit form for a bug, with every field as the user sees it. */
    BugForm open(int bugId);

    /**
     * Submits the form ("Save and Return"). For an edit, fields the form doesn't set keep the
     * values the page showed, as when a user changes one field.
     */
    Outcome save(BugForm form);
}
