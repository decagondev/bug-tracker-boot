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

    private org.springframework.context.ApplicationEventPublisher events = event -> { };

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

    /** The comment with this id if it is on this bug (W20.S3). */
    public java.util.Optional<Comment> find(int bugId, int id) {
        return comments.find(id).filter(c -> c.bugId() == bugId);
    }

    /** Changes the comment's text, as edited now (W20.S3); the text is already checked. */
    public Comment edit(Comment comment, String text) {
        return comments.edit(comment, text, clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
    }

    /** Removes the comment (W20.S3). */
    public void delete(Comment comment) {
        comments.delete(comment.id());
    }

    /** Adds the comment as written now; the text is already checked. */
    public Comment add(int bugId, Person author, String text) {
        Comment added = comments.add(bugId, author, clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MILLIS),
                text);
        events.publishEvent(new BugActivity(bugId, BugActivity.COMMENT, author));
        return added;
    }

    /** Where a new comment is told (W22.S2), so the bug's watchers hear of it; nowhere until set. */
    @org.springframework.beans.factory.annotation.Autowired
    public void setEvents(org.springframework.context.ApplicationEventPublisher events) {
        this.events = events;
    }
}
