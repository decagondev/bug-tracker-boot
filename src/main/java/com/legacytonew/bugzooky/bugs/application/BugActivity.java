package com.legacytonew.bugzooky.bugs.application;

import com.legacytonew.bugzooky.people.domain.Person;
import java.util.Set;

/**
 * Something done to a bug that people hear of (W22.S2, W22.S3): a recorded change, a comment, or a comment's
 * edit; who did it (null if nobody signed in); and the names it newly mentions. Published when it is kept.
 */
public record BugActivity(int bugId, String kind, Person actor, Set<String> mentions) {

    public static final String CHANGE = "change";
    public static final String COMMENT = "comment";
    /** A comment changed: its watchers hear nothing, only those it newly mentions. */
    public static final String EDIT = "edit";
    /** What a person mentioned hears of, in place of the comment. */
    public static final String MENTION = "mention";

    public BugActivity(int bugId, String kind, Person actor) {
        this(bugId, kind, actor, Set.of());
    }
}
