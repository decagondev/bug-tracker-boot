package com.legacytonew.bugzooky.web.mvc.admin;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.web.mvc.convert.EntityIdConverter;
import com.legacytonew.bugzooky.web.mvc.convert.LegacyIntegers;
import org.springframework.web.util.HtmlUtils;

/**
 * Reads a posted components form the way {@code AdministerComponentsActionBean} did, without its side
 * effects: the rows, the ids to delete and the errors, with Stripes' messages (BHV-038). Nothing is changed
 * here; the caller saves only a post with no errors, so a rejected save renames nothing (DEV-013, BUG-023).
 *
 * <p>Stripes' rules kept: a row is {@code components[n]} (the component's id) and
 * {@code components[n].name}; a row whose values are all blank is skipped; each value is its first, trimmed;
 * an id that finds no component makes a new one; a name is required, 3 to 25 characters; the delete boxes
 * are read as Stripes read whole numbers; the same message for the same value is listed once; a post with
 * no row at all lacks the required name. Changed: rows are read by their number, so a blank or missing
 * row above a filled one is skipped (DEV-025; with no components, the page's one row was numbered after the
 * people and failed with a 500, BUG-041), only names can be set (BUG-038), within a column "is a required
 * field" comes first, then the others by row (DEV-026), and an id or delete box that isn't a number is
 * named in its message (DEV-016; the original named the field, or the last box sent).
 */
final class ComponentSave {

    static final String LABEL = "Components Name";
    static final int NAME_MIN = 3;
    static final int NAME_MAX = 25;
    /** A row field; an index of more than nine digits is not a row any page writes. */
    private static final Pattern NAME = Pattern.compile("components\\[(\\d{1,9})\\](?:\\.([A-Za-z]+))?");
    private static final List<String> FIELDS = List.of("", "name");

    private final EntityIdConverter<Component> componentIds;

    ComponentSave(EntityIdConverter<Component> componentIds) {
        this.componentIds = componentIds;
    }

    /**
     * One row that wasn't blank, numbered from 0 in the order posted: the stored component its id names
     * (null for a new one), what was typed (first values, untrimmed: "" for the id, "name") and the name read.
     */
    record Row(Component component, Map<String, String> typed, String name, boolean nameValid) {

        /**
         * Whether Stripes made the row an item of its list: it found the component, or bound a valid name.
         * A failed save shows only those as rows (BHV-038).
         */
        boolean listed() {
            return component != null || nameValid;
        }
    }

    /**
     * @param deleteIds the ids of the ticked boxes, as read
     * @param typedDeleteIds the ticked boxes' values as sent, blank ones left out
     * @param errors the messages, in the order the page lists them; empty if the post can be saved
     * @param fieldsInError the full names of the fields with an error, by the rows' new numbers, and
     *     {@code deleteIds}
     */
    record Result(List<Row> rows, int[] deleteIds, List<String> typedDeleteIds, List<String> errors, Set<String> fieldsInError) {
    }

    private record Error(int row, String column, String field, String message, String value, boolean required) {
    }

    Result read(Map<String, String[]> params, Locale locale) {
        SortedMap<Integer, Map<String, String>> posted = new TreeMap<>();
        boolean anyRow = false;
        for (Map.Entry<String, String[]> e : params.entrySet()) {
            Matcher m = NAME.matcher(e.getKey());
            if (!m.matches()) {
                continue;
            }
            anyRow = true;
            String field = m.group(2) == null ? "" : m.group(2);
            if (FIELDS.contains(field) && e.getValue().length > 0) {
                posted.computeIfAbsent(Integer.parseInt(m.group(1)), i -> new HashMap<>()).put(field, e.getValue()[0]);
            }
        }
        List<Row> rows = new ArrayList<>();
        List<Error> errors = new ArrayList<>();
        for (Map<String, String> typed : posted.values()) {
            if (typed.values().stream().allMatch(v -> trimmed(v) == null)) {
                continue;
            }
            rows.add(read(rows.size(), typed, errors));
        }
        if (!anyRow) {
            // What Stripes did with no list at all: only a hand-made post sends no row.
            errors.add(new Error(-1, "components.name", "", LABEL + " is a required field", "", true));
        }
        List<String> typedDeleteIds = new ArrayList<>();
        List<Integer> deleteIds = new ArrayList<>();
        String[] boxes = params.get("deleteIds");
        for (String box : boxes == null ? new String[0] : boxes) {
            if (trimmed(box) == null) {
                continue;
            }
            typedDeleteIds.add(box);
            LegacyIntegers.Read read = LegacyIntegers.read(box, locale);
            if (read instanceof LegacyIntegers.Number number) {
                deleteIds.add(number.value());
            } else {
                errors.add(new Error(-1, "deleteIds", "deleteIds", deleteIdMessage(box, read, locale), box, false));
            }
        }
        Comparator<Error> order = Comparator.comparing(Error::column).thenComparing(e -> !e.required()).thenComparing(Error::row);
        Set<List<String>> listed = new LinkedHashSet<>();
        List<String> messages = errors.stream().sorted(order)
                .filter(e -> listed.add(List.of(e.column(), e.message(), e.value())))
                .map(Error::message)
                .collect(Collectors.toList());
        Set<String> fieldsInError = errors.stream().filter(e -> e.row() >= 0 || "deleteIds".equals(e.field()))
                .map(e -> e.row() >= 0 ? fieldName(e.row(), e.field()) : e.field()).collect(Collectors.toSet());
        return new Result(rows, deleteIds.stream().mapToInt(Integer::intValue).toArray(), typedDeleteIds, messages, fieldsInError);
    }

    /** The name of a row field on the page: {@code components[n]} or {@code components[n].name}. */
    static String fieldName(int row, String field) {
        return "components[" + row + "]" + (field.isEmpty() ? "" : "." + field);
    }

    private Row read(int row, Map<String, String> typed, List<Error> errors) {
        Component component = null;
        String id = trimmed(typed.get(""));
        if (id != null) {
            try {
                component = componentIds.convert(id);
            } catch (IllegalArgumentException e) {
                errors.add(new Error(row, "components", "", HtmlUtils.htmlEscape(e.getMessage()), id, false));
            }
        }
        String name = trimmed(typed.get("name"));
        boolean valid = false;
        if (name == null) {
            errors.add(new Error(row, "components.name", "name", LABEL + " is a required field", "", true));
        } else if (name.length() < NAME_MIN) {
            errors.add(new Error(row, "components.name", "name", LABEL + " must be at least " + NAME_MIN + " characters long", name, false));
        } else if (name.length() > NAME_MAX) {
            errors.add(new Error(row, "components.name", "name", LABEL + " must be no more than " + NAME_MAX + " characters long", name, false));
        } else {
            valid = true;
        }
        return new Row(component, typed, name, valid);
    }

    /** Stripes' message for a delete box that isn't a whole number, naming the value sent, escaped. */
    private static String deleteIdMessage(String box, LegacyIntegers.Read read, Locale locale) {
        String value = HtmlUtils.htmlEscape(box);
        if (read instanceof LegacyIntegers.OutOfRange) {
            return new MessageFormat("The value ({0}) entered in field Delete Ids was out of the range {1} to {2}", locale)
                    .format(new Object[] {value, Integer.MIN_VALUE, Integer.MAX_VALUE});
        }
        return "The value (" + value + ") entered in field Delete Ids must be a valid number";
    }

    private static String trimmed(String value) {
        String trimmed = value == null ? null : value.trim(); // String.trim, as Stripes trimmed
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }
}
