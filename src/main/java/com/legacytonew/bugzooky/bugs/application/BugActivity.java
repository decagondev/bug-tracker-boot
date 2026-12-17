package com.legacytonew.bugzooky.bugs.application;

import com.legacytonew.bugzooky.people.domain.Person;

/**
 * Something done to a bug that its watchers hear of (W22.S2): a recorded change, or a comment, and who did it
 * (null if nobody signed in). Published when it is kept.
 */
public record BugActivity(int bugId, String kind, Person actor) {

    public static final String CHANGE = "change";
    public static final String COMMENT = "comment";
}
