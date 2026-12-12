package com.legacytonew.bugzooky.web.mvc.bugs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.mvc.bugs.BugFormPage.Choice;

/**
 * What the bulk add/edit page shows, worked out as {@code BulkAddEditBugs.jsp}'s Stripes tags did it: one
 * row per bug, or five blank rows to add bugs; after a failed save, the rows that weren't blank. A field
 * with an error shows what was typed, any other the value read from it (trimmed, or the stored bug's).
 * Options come in id order after "Select One"; a bug's own deleted component or owner is offered
 * on its row, selected (DEV-015). The cursor starts in the first field with an error, else nowhere.
 */
public final class BulkPage {

    /** The rows Bulk Add shows. */
    static final int BLANK_ROWS = 5;

    /** One row of the table: the field values to show, by {@link BulkSave#FIELDS}, null for none. */
    public static final class Line {

        private final int index;
        private final Bug bug;
        private final Map<String, String> values;
        private final Set<String> fieldsInError;
        private final String focusField;
        private final String focusId;
        private final List<Choice> components;
        private final List<Choice> owners;
        private final List<Choice> priorities;

        private Line(int index, Bug bug, Map<String, String> values, BulkPage page, List<Component> allComponents,
                List<Person> allPeople) {
            this.index = index;
            this.bug = bug;
            this.values = values;
            this.fieldsInError = page.fieldsInError;
            this.focusField = page.focusField;
            this.focusId = page.focusId;
            this.components = choices(withOwn(allComponents, bug == null ? null : bug.getComponent(), Component::getId),
                    c -> String.valueOf(c.getId()), Component::getName, values.get("component"));
            this.owners = choices(withOwn(allPeople, bug == null ? null : bug.getOwner(), Person::getId),
                    p -> String.valueOf(p.getId()), Person::getUsername, values.get("owner"));
            this.priorities = choices(Arrays.asList(Priority.values()), Priority::name, Priority::name, values.get("priority"));
        }

        /** The ID cell's text: the stored bug's id, or nothing. */
        public String getIdText() { return bug == null || bug.getId() == null ? "" : String.valueOf(bug.getId()); }

        /** A field's name on this row: {@code bugs[n]} for the hidden id ("") or {@code bugs[n].field}. */
        public String name(String field) { return BulkSave.fieldName(index, field); }

        /** The hidden id field's value; never null, as Stripes always wrote one. */
        public String getIdValue() { String id = values.get(""); return id == null ? "" : id; }

        /** DEV-036 (W5.S5): the version a row of a stored bug shows; null for a new row, or one posted without. */
        public String getVersionValue() { return getIdValue().isEmpty() ? null : values.get("version"); }

        /** Whether a select shows "Select One" chosen: after a failed save left it blank. */
        public boolean noneSelected(String field) { return "".equals(values.get(field)); }

        /** The component options after "Select One". */
        public List<Choice> getComponents() { return components; }

        public List<Choice> getOwners() { return owners; }

        public List<Choice> getPriorities() { return priorities; }

        /** A text area's body: as Stripes wrote it, a line break first; nothing at all when there's no value. */
        public String body(String field) {
            String value = values.get(field);
            return value == null ? null : "\n" + value;
        }

        /** Whether the field has an error, so it carries {@code class="error"}. */
        public boolean error(String field) { return fieldsInError.contains(name(field)); }

        /** The element id of the field the cursor starts in, or null for any other field. */
        public String focusId(String field) { return name(field).equals(focusField) ? focusId : null; }

        /** The script Stripes put after that field to move the cursor there, or null. */
        public String focusScript(String field) {
            return name(field).equals(focusField)
                    ? "setTimeout(function(){try{var z=document.getElementById('" + focusId + "');z.focus();}catch(e){}},1);"
                    : null;
        }

        private static <T> List<Choice> choices(List<T> items, Function<T, String> value, Function<T, String> label,
                String selected) {
            List<Choice> choices = new ArrayList<>();
            items.forEach(i -> choices.add(new Choice(value.apply(i), label.apply(i), value.apply(i).equals(selected))));
            return Collections.unmodifiableList(choices);
        }

        private static <T> List<T> withOwn(List<T> all, T own, Function<T, Integer> id) {
            List<T> offered = new ArrayList<>(all);
            if (own != null && id.apply(own) != null && all.stream().noneMatch(t -> id.apply(own).equals(id.apply(t)))) {
                offered.add(own);
            }
            offered.sort(Comparator.comparing(id, Comparator.nullsLast(Comparator.naturalOrder())));
            return offered;
        }
    }

    private final Set<String> fieldsInError;
    private final String focusField;
    private final String focusId;
    private final List<Line> lines;

    private BulkPage(List<Bug> bugs, List<Map<String, String>> values, Set<String> fieldsInError, List<Component> components,
            List<Person> people) {
        this.fieldsInError = fieldsInError;
        String first = null;
        for (int row = 0; row < values.size() && first == null; row++) {
            for (String field : BulkSave.FIELDS) {
                if (fieldsInError.contains(BulkSave.fieldName(row, field))) {
                    first = BulkSave.fieldName(row, field);
                    break;
                }
            }
        }
        this.focusField = first;
        this.focusId = "stripes-" + new Random().nextInt();
        List<Line> built = new ArrayList<>();
        for (int row = 0; row < values.size(); row++) {
            built.add(new Line(row, bugs.get(row), values.get(row), this, components, people));
        }
        this.lines = Collections.unmodifiableList(built);
    }

    public List<Line> getLines() { return lines; }

    /** The page for these stored bugs, or Bulk Add's five blank rows when there are none. */
    static BulkPage of(List<Bug> bugs, List<Component> components, List<Person> people) {
        if (bugs.isEmpty()) {
            List<Bug> none = Collections.nCopies(BLANK_ROWS, null);
            return new BulkPage(none, Collections.nCopies(BLANK_ROWS, Map.of()), Set.of(), components, people);
        }
        List<Map<String, String>> values = bugs.stream().map(BulkPage::stored).collect(Collectors.toList());
        return new BulkPage(bugs, values, Set.of(), components, people);
    }

    /** The page again after a save with errors: its rows, what was typed where there's an error, else what was read. */
    static BulkPage of(BulkSave.Result result, List<Component> components, List<Person> people) {
        List<Bug> bugs = new ArrayList<>();
        List<Map<String, String>> values = new ArrayList<>();
        for (int row = 0; row < result.rows().size(); row++) {
            BulkSave.Row r = result.rows().get(row);
            Map<String, String> read = new java.util.HashMap<>();
            read.put("", r.bug() == null ? null : String.valueOf(r.bug().getId()));
            read.put("component", r.component() == null ? null : String.valueOf(r.component().getId()));
            read.put("owner", r.owner() == null ? null : String.valueOf(r.owner().getId()));
            read.put("priority", r.priority() == null ? null : r.priority().name());
            read.put("shortDescription", r.shortDescription());
            read.put("longDescription", r.longDescription());
            read.put("version", r.typed().get("version") != null ? r.typed().get("version")
                    : r.bug() == null || r.bug().getVersion() == null ? null : String.valueOf(r.bug().getVersion()));
            for (String field : BulkSave.FIELDS) {
                if (result.fieldsInError().contains(BulkSave.fieldName(row, field))) {
                    read.put(field, r.typed().get(field));
                }
            }
            bugs.add(r.bug());
            values.add(read);
        }
        return new BulkPage(bugs, values, result.fieldsInError(), components, people);
    }

    /** DEV-036: the page with these bugs' rows at their current version, so saving again replaces the other edit. */
    static BulkPage withCurrentVersions(BulkPage page, Map<Integer, Integer> versions) {
        for (Line line : page.lines) {
            String id = line.getIdValue();
            if (!id.isEmpty() && versions.containsKey(Integer.valueOf(id))) {
                line.values.put("version", String.valueOf(versions.get(Integer.valueOf(id))));
            }
        }
        return page;
    }

    private static Map<String, String> stored(Bug bug) {
        Map<String, String> values = new java.util.HashMap<>();
        values.put("", bug.getId() == null ? null : String.valueOf(bug.getId()));
        values.put("component", bug.getComponent() == null ? null : String.valueOf(bug.getComponent().getId()));
        values.put("owner", bug.getOwner() == null ? null : String.valueOf(bug.getOwner().getId()));
        values.put("priority", bug.getPriority() == null ? null : bug.getPriority().name());
        values.put("shortDescription", bug.getShortDescription());
        values.put("longDescription", bug.getLongDescription());
        values.put("version", bug.getVersion() == null ? null : String.valueOf(bug.getVersion()));
        return values;
    }
}
