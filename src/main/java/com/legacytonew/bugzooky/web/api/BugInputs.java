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
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.IntFunction;


/**
 * Checks a {@link BugInput} against the pages' rules (W6.S4) and applies it to a bug only once all of them
 * hold, so a refused request changes nothing. A component or owner must exist and not be deleted, except
 * the one the bug already has (BHV-040: a bug keeps a deleted one, DEV-015).
 */
@org.springframework.stereotype.Component
class BugInputs {

    /** The most rows one batch may hold (W6.S5); the Bulk page shows a handful. */
    static final int BATCH_MAX = 100;
    /** The Bulk page's stricter limits (BHV-034). */
    static final int SHORT_MAX = 75;
    static final int LONG_MIN = 25;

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

    /**
     * Checks a batch against the Bulk page's rules (W6.S5, BHV-034) and, only once every row holds, checks each
     * edited bug's version with {@code unchanged} (which throws on a stale one, DEV-036) and applies the rows:
     * the page's five fields, nothing else (BUG-038). Returns the bugs to save, in row order: the stored ones
     * changed, and new ones, which get no open date and no status (BHV-036). Throws
     * {@link InvalidInputException} naming every broken rule as {@code bugs[n].field}, and changes nothing.
     */
    List<Bug> applyBulk(List<BulkBugInput> rows, IntFunction<Optional<Bug>> stored, BiConsumer<Bug, Integer> unchanged) {
        List<InvalidInputException.FieldError> errors = new ArrayList<>();
        if (rows == null || rows.isEmpty() || rows.size() > BATCH_MAX) {
            throw new InvalidInputException(List.of(new InvalidInputException.FieldError("bugs",
                    "must list from 1 to " + BATCH_MAX + " bugs")));
        }
        List<Bug> bugs = new ArrayList<>();
        List<Object[]> values = new ArrayList<>();
        Set<Integer> named = new HashSet<>();
        for (int n = 0; n < rows.size(); n++) {
            String at = "bugs[" + n + "].";
            BulkBugInput row = rows.get(n);
            if (row == null) {
                errors.add(new InvalidInputException.FieldError("bugs[" + n + "]", "must be a bug"));
                bugs.add(null);
                values.add(null);
                continue;
            }
            Bug bug = null;
            if (row.id() != null) {
                bug = stored.apply(row.id()).orElse(null);
                if (bug == null) {
                    errors.add(new InvalidInputException.FieldError(at + "id", "no bug has id " + row.id()
                            + "; leave the id out to add a bug"));
                } else if (!named.add(row.id())) {
                    errors.add(new InvalidInputException.FieldError(at + "id", "bug " + row.id() + " is already in an earlier row"));
                }
                if (row.version() == null) {
                    errors.add(new InvalidInputException.FieldError(at + "version", "is required: send the version you read"));
                }
            }
            Integer componentNow = bug == null || bug.getComponent() == null ? null : bug.getComponent().getId();
            Integer ownerNow = bug == null || bug.getOwner() == null ? null : bug.getOwner().getId();
            requiredId(row.componentId(), at + "componentId", errors);
            Component component = existing(row.componentId(), componentNow, id -> components.find(id),
                    id -> components.findEvenIfDeleted(id), at + "componentId", "component", errors);
            requiredId(row.ownerId(), at + "ownerId", errors);
            Person owner = existing(row.ownerId(), ownerNow, id -> people.find(id), id -> people.findEvenIfDeleted(id),
                    at + "ownerId", "person", errors);
            if (row.priority() == null) {
                errors.add(new InvalidInputException.FieldError(at + "priority", "is required"));
            }
            Priority priority = named(Priority.class, row.priority(), at + "priority", errors);
            required(row.shortDescription(), at + "shortDescription", errors);
            if (row.shortDescription() != null && row.shortDescription().length() > SHORT_MAX) {
                errors.add(new InvalidInputException.FieldError(at + "shortDescription",
                        "must be at most " + SHORT_MAX + " characters, not " + row.shortDescription().length()));
            }
            required(row.longDescription(), at + "longDescription", errors);
            if (row.longDescription() != null && !row.longDescription().isBlank()
                    && row.longDescription().length() < LONG_MIN) {
                errors.add(new InvalidInputException.FieldError(at + "longDescription",
                        "must be at least " + LONG_MIN + " characters, not " + row.longDescription().length()));
            }
            bugs.add(bug);
            values.add(new Object[] {component, owner, priority});
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        for (int n = 0; n < rows.size(); n++) {
            if (bugs.get(n) != null) {
                unchanged.accept(bugs.get(n), rows.get(n).version());
            }
        }
        List<Bug> changed = new ArrayList<>();
        for (int n = 0; n < rows.size(); n++) {
            BulkBugInput row = rows.get(n);
            Bug bug = bugs.get(n) != null ? bugs.get(n) : new Bug();
            bug.setComponent((Component) values.get(n)[0]);
            bug.setOwner((Person) values.get(n)[1]);
            bug.setPriority((Priority) values.get(n)[2]);
            bug.setShortDescription(row.shortDescription());
            bug.setLongDescription(row.longDescription());
            changed.add(bug);
        }
        return changed;
    }

    private static void requiredId(Integer id, String field, List<InvalidInputException.FieldError> errors) {
        if (id == null) {
            errors.add(new InvalidInputException.FieldError(field, "is required"));
        }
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
