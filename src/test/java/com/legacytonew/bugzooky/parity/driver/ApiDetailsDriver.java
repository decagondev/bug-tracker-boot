package com.legacytonew.bugzooky.parity.driver;

import java.util.List;
import java.util.Map;

/**
 * Requests only a client of the API can make, which no screen sends (W9.S3): a body with properties the
 * screens don't have, and a write without the CSRF header. They carry what the pages' crafted posts proved
 * (BHV-047, BHV-052, BHV-055) over to the API, the surface that stays when the pages are gone.
 */
public interface ApiDetailsDriver extends ParityDriver {

    /** Changes a bug as the app does, with these properties added to the body, or put in place of the form's. */
    Outcome changeBugWithExtraProperties(BugForm form, Map<String, Object> extra);

    /** Sends the same change without the CSRF header; the HTTP status that came back. */
    int changeBugWithoutTheToken(BugForm form);

    /**
     * Reads an address a page had (W9.S4), following every redirect: the statuses on the way and where
     * it ends, as "301 302 -> /examples/app/bugs/2".
     */
    String whereAPageAddressLeads(String address);

    /**
     * Files a bug with this form, then changes its short description (W19.S1, DEV-048): who the API says filed
     * it, and its open date and last change as each answer gave them.
     */
    Filing fileThenChange(BugForm form, String newShortDescription);

    /**
     * Adds these comments to the bug, then lists its comments (W19.S3, DEV-048): each as "author: text", in the
     * order the API lists them.
     */
    List<String> commentOn(int bugId, String... texts);

    /**
     * Saves the bug with this priority, then saves it again unchanged, then lists its history (W19.S5,
     * DEV-048): each change as "author: field from -> to; ...", in the order the API lists them.
     */
    List<String> historyAfterReprioritising(int bugId, String priority);

    /**
     * Files a bug with this short description, then lists the bugs the signed-in person filed (W20.S1,
     * DEV-049): their short descriptions, in the list's order.
     */
    List<String> fileThenListReportedByMe(String shortDescription);

    /**
     * Comments on the bug, changes the comment's text, then reads the bug's comments (W20.S3, DEV-049): each as
     * its text, with " (edited)" after it when it says it was changed.
     */
    List<String> commentThenEdit(int bugId, String text, String changed);

    /**
     * The list as CSV for this query (W20.S4, DEV-049): its lines after the byte-order mark, split at CRLF, with
     * the Opened and Changed times left out, which depend on when the seed ran.
     */
    List<String> exportCsv(String query);

    /**
     * Labels two bugs, the second naming a label again in another case, then lists by one label (W21.S1,
     * DEV-049): the first bug's labels, the second's, the list's ids for {@code query}, then each label listed
     * as "name=bugs".
     */
    List<String> labelThenList(String query);

    /**
     * Labels two bugs, merges one label into another by renaming it, renames the result, then deletes it
     * (W21.S3, DEV-049): each label listed as "name=bugs" after each step, and the second bug's last change.
     */
    List<String> tidyLabels();

    /**
     * Marks bug 3 a duplicate of bug 2, says bug 1 blocks bug 2, then removes the block from bug 2's side (W21.S4,
     * DEV-049): bug 2's links, bug 3's status, then bug 2's links and history after the removal.
     */
    List<String> linkThenUnlink();

    /**
     * Who watches bug 2, then after a comment on it, after stopping, and after watching again (W22.S1,
     * DEV-049): each time whether the signed-in person watches, and the watchers' usernames.
     */
    List<String> watchThenStop();

    /**
     * A comment and a change on bug 2 by the signed-in person, then shaggy's notifications, after marking the
     * newest read and after marking all read (W22.S2, DEV-049): each time how many are unread, and each one.
     */
    List<String> notifyThenRead();

    /**
     * A comment on bug 3 mentioning velma, then its edit adding daphne, by the signed-in person; then velma's,
     * daphne's and shaggy's notifications (W22.S3, DEV-049).
     */
    List<String> mentionThenEdit();

    /** A bug's reporter (a username, or null) and times, as the filing and then the change answered. */
    record Filing(String reporter, String openDate, String updatedWhenFiled, String updatedAfterTheChange) { }
}
