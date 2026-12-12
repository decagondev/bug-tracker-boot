package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The lists a client needs to show and fill in a bug (W6.S2): components and people (not deleted, by id, as
 * the pages' choices list them) and the statuses and priorities, in the forms' order.
 */
@RestController
@RequestMapping(ApiPaths.BASE)
@Tag(name = "Reference data", description = "Components, people, statuses and priorities, to show and fill in a bug")
class ReferenceDataController {

    private final ComponentService components;
    private final PersonService people;

    ReferenceDataController(ComponentService components, PersonService people) {
        this.components = components;
        this.people = people;
    }

    @GetMapping("/components")
    List<ComponentDto> components() {
        return components.findAll().stream().map(ComponentDto::of).toList();
    }

    @GetMapping("/people")
    List<PersonDto> people() {
        return people.findAll().stream().map(PersonDto::of).toList();
    }

    @GetMapping("/statuses")
    List<String> statuses() {
        return Arrays.stream(Status.values()).map(Status::name).toList();
    }

    @GetMapping("/priorities")
    List<String> priorities() {
        return Arrays.stream(Priority.values()).map(Priority::name).toList();
    }
}
