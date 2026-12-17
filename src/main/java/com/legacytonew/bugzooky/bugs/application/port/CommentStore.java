package com.legacytonew.bugzooky.bugs.application.port;

import com.legacytonew.bugzooky.bugs.domain.Comment;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Instant;
import java.util.List;

/** Where the comments on bugs are kept (W19.S3, ADR-022). */
public interface CommentStore {

    /** Adds a comment to the bug, with the next id; the comment as stored. */
    Comment add(int bugId, Person author, Instant createdDate, String text);

    /** The bug's comments, oldest first. */
    List<Comment> of(int bugId);

    /**
     * The ids of the bugs with a comment holding this text, already lower case (W20.S2); compared in Java, as the
     * bug fields are, so case is ignored the same way on every database.
     */
    java.util.Set<Integer> bugsMentioning(String lowerCaseText);

    /** Empties the store; ids start again from 0 (the test reset hook's fresh start). */
    void deleteAll();
}
