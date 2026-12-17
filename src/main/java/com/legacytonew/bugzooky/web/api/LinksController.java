package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.application.LinkService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Link;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.security.Logins;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Links between bugs (W21.S4, ADR-023, DEV-049), by whoever is signed in. A link names its kind as this bug
 * sees it and the other bug, which must be another bug, not linked to this one already; a bug is a duplicate
 * of one bug at most, and marking it one closes it. An unknown bug, or a link it hasn't, is a 404 problem.
 */
@RestController
@RequestMapping(ApiPaths.BASE + "/bugs/{id}/links")
@Tag(name = "Links", description = "Links between bugs: duplicates, blockers and relations")
class LinksController {

    private static final String KINDS = Arrays.stream(Link.Kind.values()).map(Enum::name)
            .collect(Collectors.joining(", "));

    private final BugService bugs;
    private final LinkService links;
    private final PersonService people;

    LinksController(BugService bugs, LinkService links, PersonService people) {
        this.bugs = bugs;
        this.links = links;
        this.people = people;
    }

    @GetMapping
    List<LinkDto> list(@PathVariable int id) {
        bug(id);
        return links.of(id).stream().map(s -> LinkDto.of(s, bug(s.other()))).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED) // ResponseEntity.created answers it; this tells the contract
    ResponseEntity<LinkDto> add(@PathVariable int id, @RequestBody LinkInput input, HttpServletRequest request) {
        bug(id);
        List<InvalidInputException.FieldError> errors = new ArrayList<>();
        Optional<Link.Kind> kind = Arrays.stream(Link.Kind.values()).filter(k -> k.name().equals(input.kind()))
                .findFirst();
        if (input.kind() == null) {
            errors.add(new InvalidInputException.FieldError("kind", "is required"));
        } else if (kind.isEmpty()) {
            errors.add(new InvalidInputException.FieldError("kind", "must be one of " + KINDS));
        }
        Integer other = input.bugId();
        if (other == null) {
            errors.add(new InvalidInputException.FieldError("bugId", "is required"));
        } else if (other == id) {
            errors.add(new InvalidInputException.FieldError("bugId", "must be another bug"));
        } else if (bugs.find(other).isEmpty()) {
            errors.add(new InvalidInputException.FieldError("bugId", "names no bug: " + other));
        } else if (links.linked(id, other)) {
            errors.add(new InvalidInputException.FieldError("bugId", "is linked to this bug already"));
        }
        if (errors.isEmpty() && kind.orElseThrow().type() == Link.Type.duplicate) {
            int duplicate = kind.get().fromTheOtherEnd() ? other : id;
            links.duplicateOf(duplicate).ifPresent(of -> errors.add(new InvalidInputException.FieldError("kind",
                    "bug " + duplicate + " is a duplicate of bug " + of + " already")));
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        LinkService.Seen seen = links.add(id, kind.orElseThrow(), other, author());
        return ResponseEntity
                .created(URI.create(request.getContextPath() + ApiPaths.BASE + "/bugs/" + id + "/links/" + seen.id()))
                .body(LinkDto.of(seen, bug(other)));
    }

    @DeleteMapping("/{linkId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable int id, @PathVariable int linkId) {
        bug(id);
        if (!links.remove(id, linkId, author())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Bug " + id + " has no link with id " + linkId + ".");
        }
    }

    private Bug bug(int id) {
        return bugs.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No bug has id " + id + "."));
    }

    private Person author() {
        return Logins.current().map(people::asStored).orElse(null);
    }
}
