package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.function.IntFunction;


/**
 * Checks a {@link BugInput} against the pages' rules (W6.S4) and applies it to a bug only once all of them
 * hold, so a refused request changes nothing. A component or owner must exist and not be deleted, except
 * the one the bug already has (BHV-040: a bug keeps a deleted one, DEV-015).
 */
@org.springframework.stereotype.Component
class BugInputs {

    private final ComponentService components;
    private final PersonService people;

    BugInputs(ComponentService components, PersonService people) {
        this.components = components;
        this.people = people;
    }

    /**
     * Applies the input to {@code bug} (a new one, or the stored one being changed), or throws
     * {@link InvalidInputException} with every broken rule and changes nothing.
     */
    void apply(BugInput input, Bug bug, boolean change, ZoneId zone) {
        List<InvalidInputException.FieldError> errors = new ArrayList<>();
        required(input.shortDescription(), "shortDescription", errors);
        required(input.longDescription(), "longDescription", errors);
        Status status = named(Status.class, input.status(), "status", errors);
        Priority priority = named(Priority.class, input.priority(), "priority", errors);
        Component component = existing(input.componentId(), bug.getComponent() == null ? null : bug.getComponent().getId(),
                id -> components.find(id), id -> components.findEvenIfDeleted(id), "componentId", "component", errors);
        Person owner = existing(input.ownerId(), bug.getOwner() == null ? null : bug.getOwner().getId(),
                id -> people.find(id), id -> people.findEvenIfDeleted(id), "ownerId", "person", errors);
        Float percent = input.percentComplete();
        if (percent != null && (percent < 0 || percent > 1)) {
            errors.add(new InvalidInputException.FieldError("percentComplete", "must be a fraction from 0 to 1"));
        }
        if (change && input.version() == null) {
            errors.add(new InvalidInputException.FieldError("version", "is required: send the version you read"));
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        bug.setShortDescription(input.shortDescription());
        bug.setLongDescription(input.longDescription());
        bug.setStatus(status);
        bug.setPriority(priority);
        bug.setComponent(component);
        bug.setOwner(owner);
        bug.setDueDate(input.dueDate() == null ? null : Date.from(input.dueDate().atStartOfDay(zone).toInstant()));
        bug.setPercentComplete(percent);
    }

    private static void required(String text, String field, List<InvalidInputException.FieldError> errors) {
        if (text == null || text.isBlank()) {
            errors.add(new InvalidInputException.FieldError(field, "is required"));
        }
    }

    private static <E extends Enum<E>> E named(Class<E> type, String name, String field,
            List<InvalidInputException.FieldError> errors) {
        if (name == null) {
            return null;
        }
        Optional<E> value = Arrays.stream(type.getEnumConstants()).filter(e -> e.name().equals(name)).findFirst();
        if (value.isEmpty()) {
            errors.add(new InvalidInputException.FieldError(field, "must be one of "
                    + Arrays.stream(type.getEnumConstants()).map(Enum::name).toList() + ", not " + name));
        }
        return value.orElse(null);
    }

    private static <T> T existing(Integer id, Integer current, IntFunction<Optional<T>> live,
            IntFunction<Optional<T>> evenIfDeleted, String field, String what,
            List<InvalidInputException.FieldError> errors) {
        if (id == null) {
            return null;
        }
        Optional<T> found = id.equals(current) ? evenIfDeleted.apply(id) : live.apply(id);
        if (found.isEmpty()) {
            errors.add(new InvalidInputException.FieldError(field, "no " + what + " has id " + id));
        }
        return found.orElse(null);
    }
}
