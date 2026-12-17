package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.application.LabelService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.web.security.Logins;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Labels (W21.S1, ADR-023, DEV-049): every name listed with how many bugs have it, and a bug's labels set
 * together, by whoever is signed in. Each name is trimmed, 1 to 40 characters with no comma, at most 20 on a
 * bug; one
 * already listed, whatever its case, is that label. An unknown bug is a 404 problem. Anyone signed in may
 * also rename, merge and delete labels (W21.S3), as anyone may administer (BHV-042).
 */
@RestController
@RequestMapping(ApiPaths.BASE)
@Tag(name = "Labels", description = "Labels: free text anyone adds to a bug, one list of names")
class LabelsController {

    static final int NAME_MAX = 40;
    static final int PER_BUG_MAX = 20;

    private final BugService bugs;
    private final LabelService labels;
    private final PersonService people;

    LabelsController(BugService bugs, LabelService labels, PersonService people) {
        this.bugs = bugs;
        this.labels = labels;
        this.people = people;
    }

    @GetMapping("/labels")
    List<LabelDto> list() {
        return labels.all().stream().map(LabelDto::of).toList();
    }

    /** Makes these the bug's labels, and no others: the bug's labels as stored, in order. */
    @PutMapping("/bugs/{id}/labels")
    List<String> set(@PathVariable int id, @RequestBody LabelsInput input) {
        if (bugs.find(id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No bug has id " + id + ".");
        }
        return labels.set(id, checked(input), Logins.current().map(people::asStored).orElse(null));
    }

    /** Renames a label, or merges it into the one with that name, whatever its case (W21.S3). */
    @PutMapping("/labels/{id}")
    LabelDto rename(@PathVariable int id, @RequestBody LabelInput input) {
        List<InvalidInputException.FieldError> errors = new ArrayList<>();
        String name = name(input.name(), "name", errors);
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        return labels.rename(id, name, Logins.current().map(people::asStored).orElse(null)).map(LabelDto::of)
                .orElseThrow(() -> noLabel(id));
    }

    /** Deletes a label, from every bug too (W21.S3). */
    @DeleteMapping("/labels/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable int id) {
        if (!labels.delete(id, Logins.current().map(people::asStored).orElse(null))) {
            throw noLabel(id);
        }
    }

    private static ResponseStatusException noLabel(int id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No label has id " + id + ".");
    }

    private static List<String> checked(LabelsInput input) {
        if (input.labels() == null) {
            throw refused("labels", "is required");
        }
        if (input.labels().size() > PER_BUG_MAX) {
            throw refused("labels", "must be at most " + PER_BUG_MAX + " labels, not " + input.labels().size());
        }
        List<String> names = new ArrayList<>();
        List<InvalidInputException.FieldError> errors = new ArrayList<>();
        for (int i = 0; i < input.labels().size(); i++) {
            names.add(name(input.labels().get(i), "labels[" + i + "]", errors));
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        return names;
    }

    /** A name trimmed, and what is wrong with it added to the errors: blank, a comma, or too long. */
    private static String name(String raw, String field, List<InvalidInputException.FieldError> errors) {
        String name = raw == null ? "" : raw.strip();
        if (name.isEmpty()) {
            errors.add(new InvalidInputException.FieldError(field, "is required"));
        } else if (name.contains(",")) {
            errors.add(new InvalidInputException.FieldError(field, "must not contain a comma"));
        } else if (name.length() > NAME_MAX) {
            errors.add(new InvalidInputException.FieldError(field,
                    "must be at most " + NAME_MAX + " characters, not " + name.length()));
        }
        return name;
    }

    private static InvalidInputException refused(String field, String message) {
        return new InvalidInputException(List.of(new InvalidInputException.FieldError(field, message)));
    }
}
