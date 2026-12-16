package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.domain.Comment;
import java.time.Instant;

/** A comment on a bug as the API shows it (W19.S3): who wrote it, when, and its text. */
public record CommentDto(int id, PersonDto author, Instant createdDate, String text) {

    static CommentDto of(Comment comment) {
        return new CommentDto(comment.id(), comment.author() == null ? null : PersonDto.of(comment.author()),
                comment.createdDate(), comment.text());
    }
}
