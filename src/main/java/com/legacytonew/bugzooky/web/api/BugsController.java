package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.application.BugPage;
import com.legacytonew.bugzooky.bugs.application.BugSearch;
import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.application.BugSort;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Clock;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * The bugs (W6.S3): the list, filtered by any of {@code status} and {@code priority} (each may repeat),
 * {@code componentId}, {@code ownerId} and text {@code q} in the short description, sorted by
 * {@code sort=field} or {@code sort=field,desc}, one {@code page} (from 0) of {@code size} (1 to 100); and one
 * bug by id. A parameter it can't use is a 400 problem, an unknown bug a 404 problem.
 */
@RestController
@RequestMapping(ApiPaths.BASE + "/bugs")
@Tag(name = "Bugs", description = "The bug list, filtered, sorted and paged, and one bug")
class BugsController {

    private final BugService bugs;
    private final Clock clock;

    BugsController(BugService bugs, Clock clock) {
        this.bugs = bugs;
        this.clock = clock;
    }

    @GetMapping
    BugPageDto list(@RequestParam(required = false) List<Status> status,
            @RequestParam(required = false) List<Priority> priority,
            @RequestParam(required = false) Integer componentId, @RequestParam(required = false) Integer ownerId,
            @RequestParam(required = false) String q, @RequestParam(defaultValue = "id") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + BugSearch.DEFAULT_SIZE) int size) {
        String[] parts = sort.split(",", -1);
        if (parts.length > 2 || parts.length == 2 && !List.of("asc", "desc").contains(parts[1])) {
            throw badRequest("Sort by a field, optionally followed by \",asc\" or \",desc\": not " + sort + ".");
        }
        BugSearch search;
        try {
            search = new BugSearch(status == null ? null : java.util.Set.copyOf(status),
                    priority == null ? null : java.util.Set.copyOf(priority), componentId, ownerId, q,
                    sortField(parts[0]), parts.length == 2 && parts[1].equals("desc"), page, size);
        } catch (IllegalArgumentException e) {
            throw badRequest(e.getMessage());
        }
        BugPage found = bugs.search(search);
        return new BugPageDto(found.items().stream().map(b -> BugSummaryDto.of(b, clock.getZone())).toList(),
                found.page(), found.size(), found.totalItems(), found.totalPages());
    }

    @GetMapping("/{id}")
    BugDto one(@PathVariable int id) {
        return bugs.find(id).map(b -> BugDto.of(b, clock.getZone()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No bug has id " + id + "."));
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
