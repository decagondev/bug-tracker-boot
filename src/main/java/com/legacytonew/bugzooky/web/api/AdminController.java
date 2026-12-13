package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.rules.LegacyEmails;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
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
 * Administering components and people (W6.S7), one at a time, with the admin page's rules (BHV-038,
 * BHV-039); the lists are {@link ReferenceDataController}'s. Text is trimmed, as the page trimmed it. A
 * delete keeps the component or person on the bugs that name them (BHV-040). Any logged-in user can
 * administer (BHV-042). A broken rule is a 400 problem naming each field, an unknown id a 404 problem.
 */
@RestController
@RequestMapping(ApiPaths.BASE)
@Tag(name = "Administration", description = "Adding, changing and deleting components and people")
class AdminController {

    static final int COMPONENT_MIN = 3;
    static final int COMPONENT_MAX = 25;
    static final int USERNAME_MIN = 3;
    static final int USERNAME_MAX = 15;
    static final int NAME_MAX = 25;
    static final int PASSWORD_MIN = 6;
    static final int PASSWORD_MAX = 20;

    private final ComponentService components;
    private final PersonService people;

    AdminController(ComponentService components, PersonService people) {
        this.components = components;
        this.people = people;
    }

    @GetMapping("/components/{id}")
    ComponentDto component(@PathVariable int id) {
        return ComponentDto.of(components.find(id).orElseThrow(() -> notFound("component", id)));
    }

    @PostMapping("/components")
    @ResponseStatus(HttpStatus.CREATED) // ResponseEntity.created answers it; this tells the contract
    ResponseEntity<ComponentDto> addComponent(@RequestBody ComponentInput input, HttpServletRequest request) {
        Component component = new Component();
        component.setName(componentName(input));
        components.saveAndDelete(List.of(component), null);
        return ResponseEntity.created(address(request, "components", component.getId())).body(ComponentDto.of(component));
    }

    @PutMapping("/components/{id}")
    ComponentDto renameComponent(@PathVariable int id, @RequestBody ComponentInput input) {
        Component component = components.find(id).orElseThrow(() -> notFound("component", id));
        component.setName(componentName(input));
        components.saveAndDelete(List.of(component), null);
        return ComponentDto.of(component);
    }

    @DeleteMapping("/components/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteComponent(@PathVariable int id) {
        components.find(id).orElseThrow(() -> notFound("component", id));
        components.saveAndDelete(List.of(), new int[] {id});
    }

    @GetMapping("/people/{id}")
    PersonDto person(@PathVariable int id) {
        return PersonDto.of(people.find(id).orElseThrow(() -> notFound("person", id)));
    }

    @PostMapping("/people")
    @ResponseStatus(HttpStatus.CREATED) // ResponseEntity.created answers it; this tells the contract
    ResponseEntity<PersonDto> addPerson(@RequestBody PersonInput input, HttpServletRequest request) {
        Person person = new Person();
        apply(input, person, true);
        people.saveAndDelete(List.of(person), null);
        return ResponseEntity.created(address(request, "people", person.getId())).body(PersonDto.of(person));
    }

    @PutMapping("/people/{id}")
    PersonDto changePerson(@PathVariable int id, @RequestBody PersonInput input) {
        Person person = people.find(id).orElseThrow(() -> notFound("person", id));
        apply(input, person, false);
        people.saveAndDelete(List.of(person), null);
        return PersonDto.of(person);
    }

    @DeleteMapping("/people/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deletePerson(@PathVariable int id) {
        people.find(id).orElseThrow(() -> notFound("person", id));
        people.saveAndDelete(List.of(), new int[] {id});
    }

    private static String componentName(ComponentInput input) {
        List<InvalidInputException.FieldError> errors = new ArrayList<>();
        String name = text(input.name(), "name", COMPONENT_MIN, COMPONENT_MAX, errors);
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        return name;
    }

    /** Checks every rule, then applies the input to the person; or throws naming each broken rule. */
    private void apply(PersonInput input, Person person, boolean isNew) {
        List<InvalidInputException.FieldError> errors = new ArrayList<>();
        String username = text(input.username(), "username", USERNAME_MIN, USERNAME_MAX, errors);
        if (username != null && takenBySomeoneElse(username, person.getId())) {
            errors.add(new InvalidInputException.FieldError("username", "is already taken: " + username));
        }
        String firstName = text(input.firstName(), "firstName", 1, NAME_MAX, errors);
        String lastName = text(input.lastName(), "lastName", 1, NAME_MAX, errors);
        String email = null;
        if (input.email() != null && !input.email().isBlank()) {
            Optional<String> address = LegacyEmails.read(input.email());
            if (address.isEmpty()) {
                errors.add(new InvalidInputException.FieldError("email", "is not a valid email address: " + input.email().trim()));
            }
            email = address.orElse(null);
        }
        String password = null;
        if (isNew) {
            password = text(input.password(), "password", PASSWORD_MIN, PASSWORD_MAX, errors);
        } else if (input.password() != null) {
            errors.add(new InvalidInputException.FieldError("password",
                    "can't be changed here: any logged-in user can administer, so leave it out"));
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        person.setUsername(username);
        person.setFirstName(firstName);
        person.setLastName(lastName);
        person.setEmail(email);
        if (isNew) {
            person.setPassword(password); // hashed by PersonService before it is stored (RISK-001)
        }
    }

    /** DEV-030: a username is one person's, ignoring case; a person may change the case of their own. */
    private boolean takenBySomeoneElse(String username, Integer id) {
        String wanted = username.toLowerCase(Locale.ROOT);
        return people.findAll().stream().anyMatch(p -> !p.getId().equals(id) && p.getUsername() != null
                && p.getUsername().toLowerCase(Locale.ROOT).equals(wanted));
    }

    /** A required text, trimmed, from {@code min} to {@code max} characters: read, or an error. */
    private static String text(String value, String field, int min, int max, List<InvalidInputException.FieldError> errors) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            errors.add(new InvalidInputException.FieldError(field, "is required"));
        } else if (trimmed.length() < min || trimmed.length() > max) {
            errors.add(new InvalidInputException.FieldError(field,
                    "must be from " + min + " to " + max + " characters, not " + trimmed.length()));
        } else {
            return trimmed;
        }
        return null;
    }

    private static URI address(HttpServletRequest request, String collection, int id) {
        return URI.create(request.getContextPath() + ApiPaths.BASE + "/" + collection + "/" + id);
    }

    private static ResponseStatusException notFound(String what, int id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No " + what + " has id " + id + ".");
    }
}
