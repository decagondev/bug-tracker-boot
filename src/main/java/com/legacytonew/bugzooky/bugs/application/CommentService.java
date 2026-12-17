package com.legacytonew.bugzooky.bugs.application;

import com.legacytonew.bugzooky.bugs.application.port.CommentStore;
import com.legacytonew.bugzooky.bugs.domain.Comment;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * The comments on bugs (W19.S3, ADR-022): listed oldest first, and added by someone now. A comment is a row of
 * its own: the bug, its version and its last change stay as they were.
 */
@Service
public class CommentService {

    private final CommentStore comments;
    private final Clock clock;

    public CommentService(CommentStore comments, Clock clock) {
        this.comments = comments;
        this.clock = clock;
    }

    public List<Comment> of(int bugId) {
        return comments.of(bugId);
    }

    /** The ids of the bugs with a comment holding this lower-case text (W20.S2). */
    public java.util.Set<Integer> bugsMentioning(String lowerCaseText) {
        return comments.bugsMentioning(lowerCaseText);
    }

    /** Adds the comment as written now; the text is already checked. */
    public Comment add(int bugId, Person author, String text) {
        return comments.add(bugId, author, clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MILLIS), text);
    }
}
