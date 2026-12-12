package com.legacytonew.bugzooky.web.mvc.admin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.mvc.register.RegisterController;
import com.legacytonew.bugzooky.web.mvc.convert.EntityIdConverter;
import com.legacytonew.bugzooky.web.mvc.convert.LegacyEmails;
import com.legacytonew.bugzooky.web.mvc.convert.LegacyIntegers;
import org.springframework.web.util.HtmlUtils;

/**
 * Reads a posted people form the way {@code AdministerPeopleActionBean} did, without its side effects: the
 * rows, the ids to delete and the errors, with Stripes' messages (BHV-039). Nothing is changed here; the
 * caller saves only a post with no errors, so a rejected save renames no one (DEV-013, BUG-023).
 *
 * <p>Stripes' rules kept: a row is {@code people[n]} (the person's id) and {@code people[n].<field>}; a row
 * whose values are all blank is skipped; each value is its first, trimmed; an id that finds no one makes a
 * new person; on every row the username is required, 3 to 15 characters, and the first and last names are
 * required, at most 25; an email is optional and read as Stripes read it; the delete boxes are read as
 * Stripes read whole numbers; the same message for the same value is listed once; a post with no row at
 * all lacks the required fields. Changed: a new person needs a password, 6 to 20 characters, the rule the
 * bean always had for a password it never asked for (DEV-009, BUG-009); rows are read by their number, so a
 * gap is skipped (DEV-025; it was a 500); only the page's fields can be set, so neither an id nor an
 * existing person's password (DEV-024, BUG-038); within a column "is a required field" comes first, then
 * the others by row (DEV-026); a delete box that isn't a number is named in its message (DEV-016).
 */
final class PeopleSave {

    static final int USERNAME_MIN = 3;
    static final int USERNAME_MAX = 15;
    static final int NAME_MAX = 25;
    static final int PASSWORD_MIN = 6;
    static final int PASSWORD_MAX = 20;
    /** The row's fields; "" is its hidden field, the person's id. */
    static final List<String> FIELDS = List.of("", "username", "firstName", "lastName", "email", "password");
    /** Stripes' labels, made up from the field names. */
    static final Map<String, String> LABELS = Map.of("username", "People Username", "firstName", "People First Name",
            "lastName", "People Last Name", "password", "People Password");
    /** A row field; an index of more than nine digits is not a row any page writes. */
    private static final Pattern NAME = Pattern.compile("people\\[(\\d{1,9})\\](?:\\.([A-Za-z]+))?");

    private final EntityIdConverter<Person> personIds;
    private final java.util.function.Supplier<List<Person>> everyone;

    PeopleSave(EntityIdConverter<Person> personIds, java.util.function.Supplier<List<Person>> everyone) {
        this.personIds = personIds;
        this.everyone = everyone;
    }

    /**
     * One row that wasn't blank, numbered from 0 in the order posted: the stored person its id names (null
     * for a new one), what was typed (first values, untrimmed, by field; an existing person's password left
     * out) and the values read, by field, for the fields that were sent and are valid (a blank one is null).
     */
    record Row(Person person, Map<String, String> typed, Map<String, String> read) {

        boolean isNew() {
            return person == null;
        }

        /**
         * Whether Stripes made the row an item of its list: it found the person, or bound a value. A failed
         * save shows only those as rows (BHV-039).
         */
        boolean listed() {
            return person != null || read.values().stream().anyMatch(v -> v != null);
        }

        /** The page's fields onto a person: a password only for a new one (DEV-009, BUG-038). */
        void applyTo(Person target) {
            target.setUsername(read.get("username"));
            target.setFirstName(read.get("firstName"));
            target.setLastName(read.get("lastName"));
            if (read.containsKey("email")) {
                target.setEmail(read.get("email"));
            }
            if (isNew()) {
                target.setPassword(read.get("password"));
            }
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

    private record Error(int row, String field, String message, String value, boolean required) {

        /** The name Stripes grouped and sorted errors by: the field's, without the row. */
        String column() {
            return field.equals("deleteIds") ? field : field.isEmpty() ? "people" : "people." + field;
        }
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
            if (typed.values().stream().allMatch(v -> AdminForms.trimmed(v) == null)) {
                continue;
            }
            rows.add(read(rows.size(), typed, errors));
        }
        if (!anyRow) {
            // What Stripes did with no list at all, and the new person's password: only a hand-made post sends no row.
            for (String field : List.of("username", "firstName", "lastName", "password")) {
                errors.add(new Error(-1, field, LABELS.get(field) + " is a required field", "", true));
            }
        }
        List<String> typedDeleteIds = new ArrayList<>();
        List<Integer> deleteIds = new ArrayList<>();
        String[] boxes = params.get("deleteIds");
        for (String box : boxes == null ? new String[0] : boxes) {
            if (AdminForms.trimmed(box) == null) {
                continue;
            }
            typedDeleteIds.add(box);
            LegacyIntegers.Read read = LegacyIntegers.read(box, locale);
            if (read instanceof LegacyIntegers.Number number) {
                deleteIds.add(number.value());
            } else {
                errors.add(new Error(-1, "deleteIds", AdminForms.deleteIdMessage(box, read, locale), box, false));
            }
        }
        checkUsernames(rows, deleteIds, errors);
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

    /**
     * DEV-030 (BUG-044, W4.S5): after the save no two people may share a username, ignoring case, as
     * registration already required; the original saved a second "shaggy", who could never log in. A row
     * whose name someone else keeps (a person not on the form and not being deleted, or an earlier row) gets
     * registration's message. People being deleted free their names; a person may change the case of theirs.
     * A row that sends no username keeps its person's; a row whose id is refused is reported for that alone.
     */
    private void checkUsernames(List<Row> rows, List<Integer> deleteIds, List<Error> errors) {
        Set<Integer> onTheForm = rows.stream().filter(r -> !r.isNew()).map(r -> r.person().getId()).collect(Collectors.toSet());
        Set<String> held = new java.util.HashSet<>();
        for (Person p : everyone.get()) {
            if (!onTheForm.contains(p.getId()) && !deleteIds.contains(p.getId()) && p.getUsername() != null) {
                held.add(p.getUsername().toLowerCase(Locale.ROOT));
            }
        }
        Set<Integer> badIds = errors.stream().filter(e -> e.row() >= 0 && e.field().isEmpty()).map(Error::row)
                .collect(Collectors.toSet());
        // People keeping their own name claim it first, so the row that takes it from them is the one named.
        List<Integer> order = new java.util.ArrayList<>();
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                boolean keeps = !row.isNew() && (!row.read().containsKey("username")
                        || row.person().getUsername() != null && row.person().getUsername().equalsIgnoreCase(row.read().get("username")));
                if (keeps == (pass == 0)) {
                    order.add(i);
                }
            }
        }
        for (int i : order) {
            Row row = rows.get(i);
            String username = row.read().containsKey("username") || row.isNew() ? row.read().get("username")
                    : row.person().getUsername();
            if (username == null || badIds.contains(i) || !row.isNew() && deleteIds.contains(row.person().getId())) {
                continue;
            }
            if (!held.add(username.toLowerCase(Locale.ROOT))) {
                errors.add(new Error(i, "username", RegisterController.taken(username), username, false));
            }
        }
    }

    /** The name of a row field on the page: {@code people[n]} or {@code people[n].field}. */
    static String fieldName(int row, String field) {
        return "people[" + row + "]" + (field.isEmpty() ? "" : "." + field);
    }

    private Row read(int row, Map<String, String> typed, List<Error> errors) {
        Person person = null;
        String id = AdminForms.trimmed(typed.get(""));
        if (id != null) {
            try {
                person = personIds.convert(id);
            } catch (IllegalArgumentException e) {
                errors.add(new Error(row, "", HtmlUtils.htmlEscape(e.getMessage()), id, false));
            }
        }
        Map<String, String> kept = new HashMap<>(typed);
        Map<String, String> read = new HashMap<>();
        text(row, kept, "username", USERNAME_MIN, USERNAME_MAX, read, errors);
        text(row, kept, "firstName", 0, NAME_MAX, read, errors);
        text(row, kept, "lastName", 0, NAME_MAX, read, errors);
        if (person == null) { // an existing person's row has no password box, so one sent is ignored (BUG-038)
            text(row, kept, "password", PASSWORD_MIN, PASSWORD_MAX, read, errors);
        }
        if (kept.containsKey("email")) {
            String email = AdminForms.trimmed(kept.get("email"));
            if (email == null) {
                read.put("email", null);
            } else {
                Optional<String> address = LegacyEmails.read(email);
                if (address.isPresent()) {
                    read.put("email", address.get());
                } else {
                    errors.add(new Error(row, "email",
                            "The value (" + HtmlUtils.htmlEscape(email) + ") entered is not a valid email address", email, false));
                }
            }
        }
        return new Row(person, kept, read);
    }

    /** A required text field with a length rule: read, or an error. It is required whether it was sent or not. */
    private static void text(int row, Map<String, String> typed, String field, int min, int max,
            Map<String, String> read, List<Error> errors) {
        String value = AdminForms.trimmed(typed.get(field));
        String label = LABELS.get(field);
        if (value == null) {
            errors.add(new Error(row, field, label + " is a required field", "", true));
        } else if (value.length() < min) {
            errors.add(new Error(row, field, label + " must be at least " + min + " characters long", value, false));
        } else if (value.length() > max) {
            errors.add(new Error(row, field, label + " must be no more than " + max + " characters long", value, false));
        } else {
            read.put(field, value);
        }
    }
}
