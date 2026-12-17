package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.application.CommentService;
import com.legacytonew.bugzooky.bugs.domain.Comment;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.web.security.Logins;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * A bug's comments (W19.S3, ADR-022, DEV-048): listed oldest first, and added by whoever is signed in. The
 * text is trimmed and must be from 1 to 4,000 characters; an unknown bug is a 404 problem.
 * Its author may change a comment's text, which marks it edited, or delete it; anyone else is a 403 problem
 * (W20.S3).
 */
@RestController
@RequestMapping(ApiPaths.BASE + "/bugs/{id}/comments")
@Tag(name = "Comments", description = "A bug's comments: listed oldest first, added, and changed or deleted by their author")
class CommentsController {

    /** The longest comment kept. */
    static final int TEXT_MAX = 4000;

    private final BugService bugs;
    private final CommentService comments;
    private final PersonService people;

    CommentsController(BugService bugs, CommentService comments, PersonService people) {
        this.bugs = bugs;
        this.comments = comments;
        this.people = people;
    }

    @GetMapping
    List<CommentDto> list(@PathVariable int id) {
        known(id);
        return comments.of(id).stream().map(CommentDto::of).toList();
    }

    /** Adds a comment: 201, its address, and the comment as stored. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED) // ResponseEntity.created answers it; this tells the contract
    ResponseEntity<CommentDto> add(@PathVariable int id, @RequestBody CommentInput input, HttpServletRequest request) {
        known(id);
        String text = checked(input);
        CommentDto added = CommentDto.of(comments.add(id, Logins.current().map(people::asStored).orElse(null), text));
        return ResponseEntity.created(URI.create(request.getContextPath() + ApiPaths.BASE + "/bugs/" + id
                + "/comments/" + added.id())).body(added);
    }

    /** Changes a comment's text and marks it edited (W20.S3): only its author may. */
    @PutMapping("/{commentId}")
    CommentDto edit(@PathVariable int id, @PathVariable int commentId, @RequestBody CommentInput input) {
        Comment comment = own(id, commentId);
        return CommentDto.of(comments.edit(comment, checked(input)));
    }

    /** Deletes a comment (W20.S3): only its author may. */
    @DeleteMapping("/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable int id, @PathVariable int commentId) {
        comments.delete(own(id, commentId));
    }

    /** The comment, if it is on this bug and the signed-in person wrote it. */
    private Comment own(int id, int commentId) {
        known(id);
        Comment comment = comments.find(id, commentId).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Bug " + id + " has no comment with id " + commentId + "."));
        if (!comment.writtenBy(Logins.current().map(people::asStored).orElse(null))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the person who wrote a comment may change it.");
        }
        return comment;
    }

    private static String checked(CommentInput input) {
        String text = input.text() == null ? "" : input.text().trim();
        if (text.isEmpty()) {
            throw new InvalidInputException(List.of(new InvalidInputException.FieldError("text", "is required")));
        }
        if (text.length() > TEXT_MAX) {
            throw new InvalidInputException(List.of(new InvalidInputException.FieldError("text",
                    "must be at most " + TEXT_MAX + " characters, not " + text.length())));
        }
        return text;
    }

    private void known(int id) {
        if (bugs.find(id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No bug has id " + id + ".");
        }
    }
}
