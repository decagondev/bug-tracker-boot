package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.domain.Comment;
import java.time.Instant;

/** A comment on a bug as the API shows it (W19.S3): who wrote it, when, its text, and
 * when its author last changed it (W20.S3; null if never). */
public record CommentDto(int id, PersonDto author, Instant createdDate, String text, Instant editedDate) {

    static CommentDto of(Comment comment) {
        return new CommentDto(comment.id(), comment.author() == null ? null : PersonDto.of(comment.author()),
                comment.createdDate(), comment.text(), comment.editedDate());
    }
}
