package com.legacytonew.bugzooky.bugs.adapter;

import com.legacytonew.bugzooky.bugs.application.port.CommentStore;
import com.legacytonew.bugzooky.bugs.domain.Comment;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** The comments in memory (W19.S3), with {@code bugzooky.storage=memory}, as the other in-memory stores. */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryCommentStore implements CommentStore {

    private final List<Comment> comments = new ArrayList<>();

    @Override
    public synchronized Comment add(int bugId, Person author, Instant createdDate, String text) {
        Comment comment = new Comment(comments.size(), bugId, author, createdDate, text);
        comments.add(comment);
        return comment;
    }

    @Override
    public synchronized List<Comment> of(int bugId) {
        return comments.stream().filter(c -> c.bugId() == bugId).toList();
    }

    @Override
    public synchronized java.util.Set<Integer> bugsMentioning(String lowerCaseText) {
        return comments.stream().filter(c -> c.text().toLowerCase(java.util.Locale.ROOT).contains(lowerCaseText))
                .map(Comment::bugId).collect(java.util.stream.Collectors.toSet());
    }

    @Override
    public synchronized void deleteAll() {
        comments.clear();
    }
}
