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

    /** Empties the store; ids start again from 0 (the test reset hook's fresh start). */
    void deleteAll();
}
