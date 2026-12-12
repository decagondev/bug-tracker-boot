package com.legacytonew.bugzooky.web.mvc.bugs;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.mvc.convert.EntityIdConverter;
import org.springframework.core.convert.ConversionException;
import org.springframework.core.convert.ConversionService;
import org.springframework.web.util.HtmlUtils;

/**
 * Reads a posted bulk add/edit form the way {@code MultiBugActionBean} did, without its side effects:
 * the rows, the new values and the errors, with Stripes' messages (BHV-034…BHV-036). Nothing is changed
 * here; the caller saves only a post with no errors, so a rejected save changes no bug (DEV-013, BUG-023).
 *
 * <p>Stripes' rules kept: a row is {@code bugs[n]} (the bug's id) and {@code bugs[n].<field>}; a row
 * whose values are all blank is skipped; each value is its first, trimmed; an unknown id is a new bug;
 * every field is required, the short description at most 75 characters and the long one at least 25;
 * an unknown component or owner is none; the same message for the same value in two rows is listed
 * once, and errors name no row. Changed: a blank row above a filled one is skipped like any other
 * (DEV-025; the original failed with a 500, BUG-040), only the page's five fields can be set (BUG-038),
 * and within a column "is a required field" comes first, then the others by row (DEV-026; the
 * original's order there came from a hash table).
 */
final class BulkSave {

    /** The row fields, in page order; "" is the row's own hidden field, the bug's id. */
    static final List<String> FIELDS = List.of("", "component", "owner", "priority", "shortDescription", "longDescription",
            "version"); // version: the hidden field of an edited row (DEV-036, W5.S5), never in error
    static final int SHORT_MAX = 75;
    static final int LONG_MIN = 25;
    /** A row field; an index of more than nine digits is not a row any page writes. */
    private static final Pattern NAME = Pattern.compile("bugs\\[(\\d{1,9})\\](?:\\.([A-Za-z]+))?");

    private final ConversionService conversions;
    private final EntityIdConverter<Bug> bugIds;
    private final ComponentService components;
    private final PersonService people;

    BulkSave(ConversionService conversions, EntityIdConverter<Bug> bugIds, ComponentService components, PersonService people) {
        this.conversions = conversions;
        this.bugIds = bugIds;
        this.components = components;
        this.people = people;
    }

    /**
     * One row that wasn't blank, numbered from 0 in the order posted: the stored bug its id names (null for
     * a new one), what was typed (first values, untrimmed, by field) and the values read from it.
     */
    record Row(Bug bug, Map<String, String> typed, Component component, Person owner, Priority priority,
            String shortDescription, String longDescription) {

        /** The values onto the bug: the page's five fields, nothing else (BUG-038). */
        void applyTo(Bug target) {
            target.setComponent(component);
            target.setOwner(owner);
            target.setPriority(priority);
            target.setShortDescription(shortDescription);
            target.setLongDescription(longDescription);
        }
    }

    /**
     * @param errors the messages, in the order the page lists them; empty if the rows can be saved
     * @param fieldsInError the full names of the fields with an error, by the rows' new numbers
     */
    record Result(List<Row> rows, List<String> errors, Set<String> fieldsInError) {
    }

    private record Error(int row, String field, String message, String value, boolean required) {

        /** The name Stripes grouped and sorted errors by: the field's, without the row. */
        String column() {
            return field.isEmpty() ? "bugs" : "bugs." + field;
        }
    }

    Result read(Map<String, String[]> params) {
        SortedMap<Integer, Map<String, String>> posted = new TreeMap<>();
        params.forEach((name, values) -> {
            Matcher m = NAME.matcher(name);
            String field = m.matches() ? (m.group(2) == null ? "" : m.group(2)) : null;
            if (field != null && FIELDS.contains(field) && values.length > 0) {
                posted.computeIfAbsent(Integer.parseInt(m.group(1)), i -> new HashMap<>()).put(field, values[0]);
            }
        });
        List<Row> rows = new ArrayList<>();
        List<Error> errors = new ArrayList<>();
        for (Map<String, String> typed : posted.values()) {
            if (typed.values().stream().allMatch(v -> trimmed(v) == null)) {
                continue;
            }
            rows.add(read(rows.size(), typed, errors));
        }
        Comparator<Error> order = Comparator.comparing(Error::column).thenComparing(e -> !e.required()).thenComparing(Error::row);
        Set<List<String>> listed = new LinkedHashSet<>();
        List<String> messages = errors.stream().sorted(order)
                .filter(e -> listed.add(List.of(e.column(), e.message(), e.value())))
                .map(Error::message)
                .collect(Collectors.toList());
        Set<String> fieldsInError = errors.stream().map(e -> fieldName(e.row(), e.field())).collect(Collectors.toSet());
        return new Result(rows, messages, fieldsInError);
    }

    /** The name of a row field on the page: {@code bugs[n]} or {@code bugs[n].field}. */
    static String fieldName(int row, String field) {
        return "bugs[" + row + "]" + (field.isEmpty() ? "" : "." + field);
    }

    private Row read(int row, Map<String, String> typed, List<Error> errors) {
        Bug bug = null;
        String id = trimmed(typed.get(""));
        if (id != null) {
            try {
                bug = bugIds.convert(id);
            } catch (IllegalArgumentException e) {
                errors.add(new Error(row, "", HtmlUtils.htmlEscape(e.getMessage()), id, false));
            }
        }
        Component component = convert(row, bug, "component", Component.class, typed, errors);
        Person owner = convert(row, bug, "owner", Person.class, typed, errors);
        Priority priority = convert(row, bug, "priority", Priority.class, typed, errors);
        String shortDescription = text(row, "shortDescription", typed, errors);
        if (shortDescription != null && shortDescription.length() > SHORT_MAX) {
            errors.add(new Error(row, "shortDescription",
                    "Short Description must be no more than " + SHORT_MAX + " characters long", shortDescription, false));
        }
        String longDescription = text(row, "longDescription", typed, errors);
        if (longDescription != null && longDescription.length() < LONG_MIN) {
            errors.add(new Error(row, "longDescription",
                    "Long Description must be at least " + LONG_MIN + " characters long", longDescription, false));
        }
        return new Row(bug, typed, component, owner, priority, shortDescription, longDescription);
    }

    /**
     * A select's value. Required is checked on what was typed, as Stripes did, so an id that finds nothing
     * passes and saves none (BHV-052). A deleted component or owner posted back for its own bug is kept
     * (DEV-015, BUG-024).
     */
    @SuppressWarnings("unchecked")
    private <T> T convert(int row, Bug bug, String field, Class<T> type, Map<String, String> typed, List<Error> errors) {
        String value = trimmed(typed.get(field));
        if (value == null) {
            errors.add(required(row, field));
            return null;
        }
        if (BugSave.keepsDeletedValue(bug, field, value, components, people)) {
            return (T) ("component".equals(field) ? bug.getComponent() : bug.getOwner());
        }
        try {
            return conversions.convert(value, type);
        } catch (ConversionException e) {
            errors.add(new Error(row, field, BugSave.conversionMessage(field, value), value, false));
            return null;
        }
    }

    private static String text(int row, String field, Map<String, String> typed, List<Error> errors) {
        String value = trimmed(typed.get(field));
        if (value == null) {
            errors.add(required(row, field));
        }
        return value;
    }

    private static Error required(int row, String field) {
        return new Error(row, field, BugSave.LABELS.get(field) + " is a required field", "", true);
    }

    private static String trimmed(String value) {
        String trimmed = value == null ? null : value.trim(); // String.trim, as Stripes trimmed
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }
}
