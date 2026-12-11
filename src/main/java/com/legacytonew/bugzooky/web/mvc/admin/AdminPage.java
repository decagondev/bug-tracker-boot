package com.legacytonew.bugzooky.web.mvc.admin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.domain.Person;

/**
 * What the admin page shows (BHV-037): both forms, each either as stored or as a failed save of that form
 * left it. Each form shows only its own ticks and errors: the original ticked, in the other form, the rows
 * whose ids were ticked, and listed a bad delete box under both (DEV-028, BUG-042).
 *
 * <p>After a failed save a form shows its rows as Stripes showed its list: the rows up to the last one it made
 * an item of (a found row, or one with a value it could bind) are shown, a field with an error showing what
 * was typed (even blank), a field that was sent the value read (none for blank), and any other the stored
 * value; a row before that which bound nothing is an empty item, showing only its errors. The first row after it comes back as the blank
 * row, with what was typed, flagged; any later one is gone. The boxes are ticked as sent: as typed when a box
 * had an error, else as read, so "02" ticks 2. A new row that is kept has no id, so it can be saved once
 * corrected: the original wrote "null" there for a person, which then failed as an id (DEV-029, BUG-045).
 */
public final class AdminPage {

    /** The people form's fields shown as text boxes, in page order. */
    static final List<String> PERSON_FIELDS = List.of("username", "firstName", "lastName", "email");

    /**
     * A person's row. {@code idText} is printed in the ID column; {@code hidden} is the row's hidden field's
     * value; {@code box} the delete box's value; {@code values} what each text box shows, by field (null for no
     * value at all); {@code isNew} whether the row asks for a password (DEV-009); {@code inError} the fields
     * flagged ("" for the hidden field).
     */
    public record PersonLine(int index, String idText, String hidden, String box, boolean ticked, Map<String, String> values,
            boolean isNew, Set<String> inError) {

        public String value(String field) {
            return values.get(field);
        }

        public boolean error(String field) {
            return inError.contains(field);
        }
    }

    /**
     * A component's row. {@code idText} is printed in the ID column; {@code hidden} is the row's hidden
     * field's value; {@code box} the delete box's value; {@code name} null for no value at all.
     */
    public record ComponentLine(int index, String idText, String hidden, boolean hiddenInError, String box, boolean ticked,
            String name, boolean nameInError) {
    }

    private final List<PersonLine> people;
    private final PersonLine newPerson;
    private final boolean personBoxesInError;
    private final List<ComponentLine> components;
    private final boolean boxesInError;
    private final String newComponentName;
    private final boolean newComponentInError;

    private AdminPage(List<PersonLine> people, PersonLine newPerson, boolean personBoxesInError, List<ComponentLine> components,
            boolean boxesInError, String newComponentName, boolean newComponentInError) {
        this.people = people;
        this.newPerson = newPerson;
        this.personBoxesInError = personBoxesInError;
        this.components = components;
        this.boxesInError = boxesInError;
        this.newComponentName = newComponentName;
        this.newComponentInError = newComponentInError;
    }

    /** The page as stored. */
    static AdminPage of(List<Person> people, List<Component> components) {
        List<PersonLine> lines = peopleLines(people);
        return new AdminPage(lines, blankPerson(lines.size(), Map.of(), Set.of()), false, componentLines(components), false,
                null, false);
    }

    /** The page after a failed components save; the people form as stored. */
    static AdminPage of(List<Person> people, ComponentSave.Result result) {
        boolean boxesInError = result.fieldsInError().contains("deleteIds");
        Set<String> ticked = ticked(boxesInError, result.typedDeleteIds(), result.deleteIds());
        List<ComponentLine> lines = new ArrayList<>();
        String newName = null;
        boolean newInError = false;
        List<ComponentSave.Row> rows = result.rows();
        int lastListed = rows.stream().map(ComponentSave.Row::listed).toList().lastIndexOf(true);
        for (int read = 0; read <= lastListed + 1 && read < rows.size(); read++) {
            ComponentSave.Row row = rows.get(read);
            boolean nameInError = result.fieldsInError().contains(ComponentSave.fieldName(read, "name"));
            boolean hiddenInError = result.fieldsInError().contains(ComponentSave.fieldName(read, ""));
            if (read > lastListed) {
                newName = row.typed().get("name");
                newInError = nameInError;
            } else if (row.listed()) {
                String id = id(row.component());
                lines.add(new ComponentLine(read, id, hiddenInError ? row.typed().get("") : id, hiddenInError, id,
                        !id.isEmpty() && ticked.contains(id), nameInError ? row.typed().get("name") : row.name(), nameInError));
            } else {
                String typedId = row.typed().get("");
                lines.add(new ComponentLine(read, "", typedId == null ? "" : typedId, hiddenInError, "", false,
                        row.typed().get("name"), nameInError));
            }
        }
        List<PersonLine> peopleRows = peopleLines(people);
        return new AdminPage(peopleRows, blankPerson(peopleRows.size(), Map.of(), Set.of()), false, lines, boxesInError,
                newName, newInError);
    }

    /** The page after a failed people save; the components form as stored, nothing ticked (DEV-028). */
    static AdminPage of(PeopleSave.Result result, List<Component> components) {
        boolean boxesInError = result.fieldsInError().contains("deleteIds");
        Set<String> ticked = ticked(boxesInError, result.typedDeleteIds(), result.deleteIds());
        List<PersonLine> lines = new ArrayList<>();
        PersonLine blank = null;
        List<PeopleSave.Row> rows = result.rows();
        int lastListed = rows.stream().map(PeopleSave.Row::listed).toList().lastIndexOf(true);
        for (int read = 0; read <= lastListed + 1 && read < rows.size(); read++) {
            PeopleSave.Row row = rows.get(read);
            Set<String> inError = inError(result.fieldsInError(), read);
            if (read > lastListed) {
                blank = blankPerson(read, row.typed(), inError);
            } else {
                lines.add(personLine(read, row, inError, ticked));
            }
        }
        if (blank == null) {
            blank = blankPerson(lines.size(), Map.of(), Set.of());
        }
        return new AdminPage(lines, blank, boxesInError, componentLines(components), false, null, false);
    }

    /** A row of a failed people save, listed or an empty item. */
    private static PersonLine personLine(int read, PeopleSave.Row row, Set<String> inError, Set<String> ticked) {
        Map<String, String> values = new HashMap<>();
        for (String field : PERSON_FIELDS) {
            if (inError.contains(field)) {
                values.put(field, row.typed().get(field));
            } else if (!row.listed()) {
                values.put(field, null);
            } else if (row.read().containsKey(field)) {
                values.put(field, row.read().get(field));
            } else {
                values.put(field, row.isNew() ? null : stored(row.person(), field));
            }
        }
        String typedId = row.typed().get("");
        if (!row.listed()) {
            return new PersonLine(read, "", typedId == null ? "" : typedId, "", false, values, true, inError);
        }
        String id = row.isNew() ? "" : String.valueOf(row.person().getId());
        return new PersonLine(read, id, inError.contains("") ? typedId : id, id, !id.isEmpty() && ticked.contains(id), values,
                row.isNew(), inError);
    }

    private static Set<String> ticked(boolean boxesInError, List<String> typed, int[] read) {
        return boxesInError ? Set.copyOf(typed) : Arrays.stream(read).mapToObj(String::valueOf).collect(Collectors.toSet());
    }

    /** The fields of one row that have an error: "" for its hidden field. */
    private static Set<String> inError(Set<String> fieldsInError, int row) {
        String prefix = PeopleSave.fieldName(row, "");
        return fieldsInError.stream().filter(f -> f.equals(prefix) || f.startsWith(prefix + "."))
                .map(f -> f.equals(prefix) ? "" : f.substring(prefix.length() + 1)).collect(Collectors.toSet());
    }

    private static PersonLine blankPerson(int index, Map<String, String> typed, Set<String> inError) {
        Map<String, String> values = new HashMap<>();
        PERSON_FIELDS.forEach(f -> values.put(f, inError.contains(f) ? typed.get(f) : null));
        return new PersonLine(index, "", "", "", false, values, true, inError);
    }

    private static List<PersonLine> peopleLines(List<Person> people) {
        List<PersonLine> lines = new ArrayList<>();
        for (Person p : people) {
            String id = p.getId() == null ? "" : String.valueOf(p.getId());
            Map<String, String> values = new HashMap<>();
            PERSON_FIELDS.forEach(f -> values.put(f, stored(p, f)));
            lines.add(new PersonLine(lines.size(), id, id, id, false, values, false, Set.of()));
        }
        return lines;
    }

    private static String stored(Person p, String field) {
        return switch (field) {
            case "username" -> p.getUsername();
            case "firstName" -> p.getFirstName();
            case "lastName" -> p.getLastName();
            default -> p.getEmail();
        };
    }

    private static List<ComponentLine> componentLines(List<Component> components) {
        List<ComponentLine> lines = new ArrayList<>();
        for (Component c : components) {
            String id = id(c);
            lines.add(new ComponentLine(lines.size(), id, id, false, id, false, c.getName(), false));
        }
        return lines;
    }

    private static String id(Component component) {
        return component == null || component.getId() == null ? "" : String.valueOf(component.getId());
    }

    public List<PersonLine> getPeople() {
        return people;
    }

    /**
     * The people form's blank row, after the people: {@code people[0]} when there are none (the JSP wrote
     * {@code people[]} then, which could not be saved, DEV-027), with what a failed save didn't take.
     */
    public PersonLine getNewPerson() {
        return newPerson;
    }

    /** Whether the people form's delete boxes are flagged: one of them had a value that isn't a whole number. */
    public boolean isPersonBoxesInError() {
        return personBoxesInError;
    }

    public List<ComponentLine> getComponents() {
        return components;
    }

    /**
     * The components form's blank row, after the components: 0 when there are none. The JSP reused the
     * people loop's counter then, so it was after the people, and saving it failed (DEV-027, BUG-041).
     */
    public int getNewComponent() {
        return components.size();
    }

    /** What the blank row shows: null, or the new name a failed save didn't take. */
    public String getNewComponentName() {
        return newComponentName;
    }

    public boolean isNewComponentInError() {
        return newComponentInError;
    }

    /** Whether the components form's delete boxes are flagged: one of them had a value that isn't a whole number. */
    public boolean isBoxesInError() {
        return boxesInError;
    }
}
