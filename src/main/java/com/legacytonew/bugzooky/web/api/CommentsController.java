package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.application.CommentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.web.security.Logins;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * A bug's comments (W19.S3, ADR-022, DEV-048): listed oldest first, and added by whoever is signed in. The
 * text is trimmed and must be from 1 to 4,000 characters; an unknown bug is a 404 problem.
 */
@RestController
@RequestMapping(ApiPaths.BASE + "/bugs/{id}/comments")
@Tag(name = "Comments", description = "A bug's comments: listed oldest first, and added")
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
        String text = input.text() == null ? "" : input.text().trim();
        if (text.isEmpty()) {
            throw new InvalidInputException(List.of(new InvalidInputException.FieldError("text", "is required")));
        }
        if (text.length() > TEXT_MAX) {
            throw new InvalidInputException(List.of(new InvalidInputException.FieldError("text",
                    "must be at most " + TEXT_MAX + " characters, not " + text.length())));
        }
        CommentDto added = CommentDto.of(comments.add(id, Logins.current().map(people::asStored).orElse(null), text));
        return ResponseEntity.created(URI.create(request.getContextPath() + ApiPaths.BASE + "/bugs/" + id
                + "/comments/" + added.id())).body(added);
    }

    private void known(int id) {
        if (bugs.find(id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No bug has id " + id + ".");
        }
    }
}
