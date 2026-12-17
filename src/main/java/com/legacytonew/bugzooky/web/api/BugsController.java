package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.application.BugPage;
import com.legacytonew.bugzooky.bugs.application.BugSearch;
import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.application.CommentService;
import com.legacytonew.bugzooky.bugs.application.LabelService;
import com.legacytonew.bugzooky.bugs.application.LinkService;
import com.legacytonew.bugzooky.bugs.application.HistoryService;
import java.util.HashMap;
import java.util.Map;
import com.legacytonew.bugzooky.bugs.application.BugSort;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.security.Logins;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Clock;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * The bugs (W6.S3): the list, filtered by any of {@code status} and {@code priority} (each may repeat),
 * {@code componentId}, {@code ownerId}, {@code reporterId} (who filed it, W20.S1) and text {@code q} in the
 * short or long description or a comment (W20.S2), sorted by
 * {@code sort=field} or {@code sort=field,desc}, one {@code page} (from 0) of {@code size} (1 to 100); and one
 * bug by id. A parameter it can't use is a 400 problem, an unknown bug a 404 problem.
 */
@RestController
@RequestMapping(ApiPaths.BASE + "/bugs")
@Tag(name = "Bugs", description = "The bug list, filtered, sorted and paged; one bug; filing, changing and bulk saves")
class BugsController {

    private final BugService bugs;
    private final BugInputs inputs;
    private final Clock clock;
    private final PersonService people;
    private final HistoryService history;
    private final CommentService comments;
    private final LabelService labels;
    private final LinkService links;

    BugsController(BugService bugs, BugInputs inputs, Clock clock, PersonService people, HistoryService history,
            CommentService comments, LabelService labels, LinkService links) {
        this.comments = comments;
        this.links = links;
        this.labels = labels;
        this.bugs = bugs;
        this.history = history;
        this.inputs = inputs;
        this.clock = clock;
        this.people = people;
    }

    /** Who is logged in, as stored: the reporter of a bug they file (W19.S1). */
    private Person reporter() {
        return Logins.current().map(people::asStored).orElse(null);
    }

    /** Files a new bug (W6.S4): 201, its address, and the bug as stored, with today's open date and the next id. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED) // ResponseEntity.created answers it; this tells the contract
    ResponseEntity<BugDto> create(@RequestBody BugInput input, HttpServletRequest request) {
        Bug bug = new Bug();
        inputs.apply(input, bug, false, clock.getZone());
        bug.setReporter(reporter());
        Bug saved = bugs.save(bug, null);
        return ResponseEntity.created(URI.create(request.getContextPath() + ApiPaths.BASE + "/bugs/" + saved.getId()))
                .body(BugDto.of(saved, clock.getZone(), labels.namesOf(saved.getId())));
    }

    /**
     * Replaces a bug's fields (W6.S4); its id, open date and attachments stay. The version sent must be the
     * stored one, or someone else saved it since it was read: a 409 problem, nothing changed (DEV-036).
     */
    @PutMapping("/{id}")
    BugDto replace(@PathVariable int id, @RequestBody BugInput input) {
        Bug bug = bugs.find(id).orElseThrow(() -> notFound(id));
        bugs.checkUnchanged(bug, input.version());
        Map<String, String> before = history.shown(bug);
        inputs.apply(input, bug, true, clock.getZone());
        Bug saved = bugs.save(bug, null);
        history.recordSave(id, before, history.shown(saved), reporter());
        return BugDto.of(saved, clock.getZone(), labels.namesOf(saved.getId()));
    }

    /**
     * Adds and edits several bugs at once with the Bulk page's rules (W6.S5, BHV-034, BHV-036). All or
     * nothing: a broken rule in any row is a 400 problem naming each as {@code bugs[n].field}, a stale version
     * in any row a 409 problem (DEV-036), and either way no row is saved.
     */
    @PostMapping("/batch")
    BugBatchDto batch(@RequestBody BugBatchInput input) {
        Map<Integer, Map<String, String>> before = new HashMap<>();
        List<Bug> changed = inputs.applyBulk(input.bugs(),
                id -> bugs.find(id).map(b -> {
                    before.put(id, history.shown(b));
                    return b;
                }), bugs::checkUnchanged);
        Person reporter = reporter();
        Map<Bug, Map<String, String>> edited = new java.util.IdentityHashMap<>();
        changed.stream().filter(b -> b.getId() != null).forEach(b -> edited.put(b, before.get(b.getId())));
        changed.stream().filter(b -> b.getId() == null).forEach(b -> b.setReporter(reporter));
        bugs.saveAll(changed);
        edited.forEach((b, was) -> history.recordSave(b.getId(), was, history.shown(b), reporter));
        Map<Integer, List<String>> named = labels.namesByBug();
        return new BugBatchDto(changed.stream()
                .map(b -> BugDto.of(b, clock.getZone(), named.getOrDefault(b.getId(), List.of()))).toList());
    }

    @GetMapping
    BugPageDto list(@RequestParam(required = false) List<Status> status,
            @RequestParam(required = false) List<Priority> priority,
            @RequestParam(required = false) Integer componentId, @RequestParam(required = false) Integer ownerId,
            @RequestParam(required = false) Integer reporterId,
            @RequestParam(required = false) List<String> label,
            @RequestParam(required = false) String q, @RequestParam(defaultValue = "id") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + BugSearch.DEFAULT_SIZE) int size) {
        BugPage found = bugs.search(search(status, priority, componentId, ownerId, reporterId, label, q, sort, page,
                size));
        Map<Integer, List<String>> named = labels.namesByBug();
        Map<Integer, List<Integer>> blocked = links.openBlockersByBug();
        return new BugPageDto(found.items().stream()
                .map(b -> BugSummaryDto.of(b, clock.getZone(), named.getOrDefault(b.getId(), List.of()),
                        blocked.getOrDefault(b.getId(), List.of())))
                .toList(),
                found.page(), found.size(), found.totalItems(), found.totalPages());
    }

    /**
     * Every bug the list's filters and sort match, not a page of them, as a CSV file to download (W20.S4); what
     * the list refuses, this refuses alike.
     */
    @GetMapping(value = "/export", produces = "text/csv")
    ResponseEntity<String> export(@RequestParam(required = false) List<Status> status,
            @RequestParam(required = false) List<Priority> priority,
            @RequestParam(required = false) Integer componentId, @RequestParam(required = false) Integer ownerId,
            @RequestParam(required = false) Integer reporterId,
            @RequestParam(required = false) List<String> label,
            @RequestParam(required = false) String q, @RequestParam(defaultValue = "id") String sort) {
        List<Bug> found = bugs.searchAll(search(status, priority, componentId, ownerId, reporterId, label, q, sort,
                0, BugSearch.DEFAULT_SIZE));
        Map<Integer, List<String>> named = labels.namesByBug();
        return ResponseEntity.ok()
                .contentType(new org.springframework.http.MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .header("Content-Disposition", "attachment; filename=\"bugs.csv\"")
                .body(BugsCsv.of(found.stream()
                        .map(b -> BugSummaryDto.of(b, clock.getZone(), named.getOrDefault(b.getId(), List.of()),
                                List.of()))
                        .toList()));
    }

    private BugSearch search(List<Status> status, List<Priority> priority, Integer componentId, Integer ownerId,
            Integer reporterId, List<String> label, String q, String sort, int page, int size) {
        String[] parts = sort.split(",", -1);
        if (parts.length > 2 || parts.length == 2 && !List.of("asc", "desc").contains(parts[1])) {
            throw badRequest("Sort by a field, optionally followed by \",asc\" or \",desc\": not " + sort + ".");
        }
        BugSearch search;
        try {
            search = new BugSearch(listed(status), listed(priority), componentId, ownerId, reporterId, q,
                    sortField(parts[0]), parts.length == 2 && parts[1].equals("desc"), page, size);
        } catch (IllegalArgumentException e) {
            throw badRequest(e.getMessage());
        }
        if (label != null && label.stream().anyMatch(l -> !l.isBlank())) {
            search = search.withLabelled(labels.bugsWithAny(label.stream().map(String::strip)
                    .filter(l -> !l.isEmpty()).toList()));
        }
        return search.text() == null ? search : search.withCommentMatches(comments.bugsMentioning(search.text()));
    }

    @GetMapping("/{id}")
    BugDto one(@PathVariable int id) {
        return bugs.find(id).map(b -> BugDto.of(b, clock.getZone(), labels.namesOf(id))).orElseThrow(() -> notFound(id));
    }

    /** The values listed, an empty item left out (BUG-101: Spring reads one as null, which was a 500). */
    private static <T> java.util.Set<T> listed(List<T> values) {
        return values == null ? null
                : values.stream().filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet());
    }

    private static ResponseStatusException notFound(int id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No bug has id " + id + ".");
    }

    private static BugSort sortField(String name) {
        try {
            return BugSort.valueOf(name);
        } catch (IllegalArgumentException e) {
            throw badRequest("The bugs can't be sorted by " + name + ".");
        }
    }

    private static ResponseStatusException badRequest(String detail) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, detail);
    }
}
