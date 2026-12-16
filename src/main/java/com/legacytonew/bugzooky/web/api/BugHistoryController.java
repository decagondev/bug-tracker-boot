package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.application.HistoryService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** A bug's history (W19.S5, ADR-022, DEV-048): the changes saved to it, oldest first; an unknown bug a 404. */
@RestController
@RequestMapping(ApiPaths.BASE + "/bugs/{id}/history")
@Tag(name = "History", description = "The changes saved to a bug, oldest first")
class BugHistoryController {

    private final BugService bugs;
    private final HistoryService history;

    BugHistoryController(BugService bugs, HistoryService history) {
        this.bugs = bugs;
        this.history = history;
    }

    @GetMapping
    List<BugChangeDto> list(@PathVariable int id) {
        if (bugs.find(id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No bug has id " + id + ".");
        }
        return history.of(id).stream().map(BugChangeDto::of).toList();
    }
}
