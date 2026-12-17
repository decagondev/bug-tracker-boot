package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.application.WatchService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.security.Logins;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Watching a bug (W22.S1, ADR-024, DEV-049): whether the signed-in person watches it and who does; watching
 * it, or stopping, answers the same. An unknown bug is a 404 problem.
 */
@RestController
@RequestMapping(ApiPaths.BASE + "/bugs/{id}/watch")
@Tag(name = "Watching", description = "Who watches a bug, and watching or stopping")
class WatchController {

    private final BugService bugs;
    private final WatchService watching;
    private final PersonService people;

    WatchController(BugService bugs, WatchService watching, PersonService people) {
        this.bugs = bugs;
        this.watching = watching;
        this.people = people;
    }

    @GetMapping
    WatchDto get(@PathVariable int id) {
        return answer(bug(id));
    }

    @PutMapping
    WatchDto watch(@PathVariable int id) {
        Bug bug = bug(id);
        watching.choose(id, me(), true);
        return answer(bug);
    }

    @DeleteMapping
    WatchDto stop(@PathVariable int id) {
        Bug bug = bug(id);
        watching.choose(id, me(), false);
        return answer(bug);
    }

    private WatchDto answer(Bug bug) {
        List<Person> watchers = watching.watchers(bug);
        int me = me().getId();
        return new WatchDto(watchers.stream().anyMatch(p -> p.getId() == me),
                watchers.stream().map(PersonDto::of).toList());
    }

    private Bug bug(int id) {
        return bugs.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No bug has id " + id + "."));
    }

    private Person me() {
        return people.asStored(Logins.current().orElseThrow());
    }
}
