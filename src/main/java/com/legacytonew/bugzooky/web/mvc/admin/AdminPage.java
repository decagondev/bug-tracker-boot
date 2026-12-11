package com.legacytonew.bugzooky.web.mvc.admin;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.domain.Person;

/**
 * What the admin page shows (BHV-037): the people form as the JSP wrote it, and the components form, either
 * as stored or as a failed save left it. Each form shows only its own ticks and errors: the original ticked
 * the people whose ids were ticked as components, and listed a bad delete box under both (DEV-028, BUG-042).
 */
public final class AdminPage {

    /** A person's row: their stored values, null where they have none. */
    public record PersonLine(int index, String id, String username, String firstName, String lastName, String email) {
    }

    /**
     * A component's row. {@code idText} is printed in the ID column; {@code hidden} is the row's hidden
     * field's value; {@code box} the delete box's value; {@code name} null for no value at all.
     */
    public record ComponentLine(int index, String idText, String hidden, boolean hiddenInError, String box, boolean ticked,
            String name, boolean nameInError) {
    }

    private final List<PersonLine> people;
    private final List<ComponentLine> components;
    private final boolean boxesInError;
    private final String newComponentName;
    private final boolean newComponentInError;

    private AdminPage(List<PersonLine> people, List<ComponentLine> components, boolean boxesInError, String newComponentName,
            boolean newComponentInError) {
        this.people = people;
        this.components = components;
        this.boxesInError = boxesInError;
        this.newComponentName = newComponentName;
        this.newComponentInError = newComponentInError;
    }

    /** The page as stored. */
    static AdminPage of(List<Person> people, List<Component> components) {
        List<ComponentLine> lines = new ArrayList<>();
        for (Component c : components) {
            String id = id(c);
            lines.add(new ComponentLine(lines.size(), id, id, false, id, false, c.getName(), false));
        }
        return new AdminPage(peopleLines(people), lines, false, null, false);
    }

    /**
     * The page after a failed save, as Stripes showed its list. The rows up to the last one it made an item
     * of (a found component, or a valid name) are shown, a field with an error showing what was typed and any
     * other the value read; a row before that which bound nothing is an empty item, shown from what was typed.
     * The first row after it (a new name with an error) comes back as the blank row, with what was typed,
     * flagged; any later one is gone. The boxes are ticked as sent: as typed when a box had an error, else as
     * read, so "02" ticks 2.
     */
    static AdminPage of(List<Person> people, ComponentSave.Result result) {
        boolean boxesInError = result.fieldsInError().contains("deleteIds");
        Set<String> ticked = boxesInError ? Set.copyOf(result.typedDeleteIds())
                : java.util.Arrays.stream(result.deleteIds()).mapToObj(String::valueOf).collect(Collectors.toSet());
        List<ComponentLine> lines = new ArrayList<>();
        String newName = null;
        boolean newInError = false;
        List<ComponentSave.Row> rows = result.rows();
        int lastListed = -1;
        for (int read = 0; read < rows.size(); read++) {
            if (rows.get(read).listed()) {
                lastListed = read;
            }
        }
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
        return new AdminPage(peopleLines(people), lines, boxesInError, newName, newInError);
    }

    private static List<PersonLine> peopleLines(List<Person> people) {
        List<PersonLine> lines = new ArrayList<>();
        for (Person p : people) {
            lines.add(new PersonLine(lines.size(), p.getId() == null ? "" : String.valueOf(p.getId()), p.getUsername(),
                    p.getFirstName(), p.getLastName(), p.getEmail()));
        }
        return lines;
    }

    private static String id(Component component) {
        return component == null || component.getId() == null ? "" : String.valueOf(component.getId());
    }

    public List<PersonLine> getPeople() {
        return people;
    }

    /** The people form's blank row, after the people (W3.S10 moves that form). */
    public int getNewPerson() {
        return people.size();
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

    /** Whether the delete boxes are flagged: one of them had a value that isn't a whole number. */
    public boolean isBoxesInError() {
        return boxesInError;
    }
}
