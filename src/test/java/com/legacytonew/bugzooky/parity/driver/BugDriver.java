package com.legacytonew.bugzooky.parity.driver;

import java.util.List;

/** The bug list and the single-bug form. */
public interface BugDriver extends ParityDriver {

    /** The bug list as shown, in display order. */
    List<BugRow> list();

    /** Goes to a bug's edit form like a user following a link, and reports where they end up. */
    Outcome visit(int bugId);

    /** The same with an id typed by hand into the address, which needn't be a number (BHV-051). */
    Outcome visit(String typedBugId);

    /** The add form (no bug yet), with every field as the user first sees it. */
    BugForm openNew();

    /** The choices the add form offers for a field (component, owner, priority, status), in order. */
    List<String> choices(Field field);

    /** The bug form the user is looking at now, e.g. re-displayed after a rejected save. */
    BugForm formShown();

    /** Selects these bugs on the list (none is allowed) and starts a bulk edit. */
    Outcome bulkEdit(List<Integer> bugIds);

    /**
     * BHV-018: ticks the first bug's box, Shift-clicks the last one's, and starts a bulk edit of what is then
     * ticked. Only a driver with a real browser can: the others have no script to run.
     */
    default Outcome bulkEditRange(int firstBugId, int lastBugId) {
        throw new NotCovered("Shift-click needs a browser that runs the list's script");
    }

    /** Follows the navigation's "Bulk Add" link. */
    Outcome bulkAdd();

    /**
     * The rows of the bulk form shown now, top to bottom: bug id (empty for a new row), component,
     * owner, priority, short and long description. An unselected choice reads as "".
     */
    List<BugForm> bulkRowsShown();

    /** Fills the bulk form shown now, row by row (fields a row doesn't set stay as shown), and saves. */
    Outcome saveBulk(List<BugForm> rows);

    /** The edit form for a bug, with every field as the user sees it. */
    BugForm open(int bugId);

    /**
     * Submits the form ("Save and Return"). For an edit, fields the form doesn't set keep the
     * values the page showed, as when a user changes one field.
     */
    Outcome save(BugForm form);

    /** Submits the form with "Save and Add Another". */
    Outcome saveAndAddAnother(BugForm form);
}
