package com.legacytonew.bugzooky.web.mvc.bugs;

import java.text.Collator;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;

import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.mvc.LegacyDates;
import com.legacytonew.bugzooky.web.mvc.convert.PercentFormatter;

/**
 * What the bug form shows, worked out the way the original's Stripes tags did it (Stripes 1.6's
 * {@code BeanFirstPopulationStrategy}): a field with an error shows what was typed; any other shows the
 * bug's value, else the form's default (priority Medium, and status New since DEV-014), else what was
 * typed. Dates and percentages are written in the server's locale, as Stripes did (BUG-019). The
 * cursor starts in the first field with an error, else in the short description.
 */
public final class BugFormPage {

    /** The form's fields, in page order. */
    static final List<String> FIELDS = List.of("bug", "bug.component", "bug.owner", "bug.priority", "bug.status",
            "bug.dueDate", "bug.percentComplete", "bug.shortDescription", "bug.longDescription", "newAttachment");
    /** The fields Stripes names in {@code __fp}: its selects and checkboxes. */
    static final List<String> SELECTS = List.of("bug.component", "bug.owner", "bug.priority");
    private static final String FOCUS_WITHOUT_ERRORS = "bug.shortDescription";
    private static final Set<String> TEXT_INPUTS = Set.of("bug.dueDate", "bug.percentComplete", "bug.shortDescription");

    /** A select option or radio button. */
    public record Choice(String value, String label, boolean selected) {
    }

    private final Bug bug;
    private final Set<String> fieldsInError;
    private final Map<String, String> values;
    private final String idText;
    private final String openedOn;
    private final List<Choice> components;
    private final List<Choice> owners;
    private final List<Choice> priorities;
    private final List<Choice> statuses;
    private final String focusField;
    private final String focusId;

    private BugFormPage(Builder b) {
        this.bug = b.bug;
        this.fieldsInError = b.fieldsInError;
        this.values = b.values;
        this.idText = bug == null || bug.getId() == null ? "n/a" : String.valueOf(bug.getId());
        this.openedOn = bug == null ? "" : b.dates.medium(bug.getOpenDate());
        this.components = b.components;
        this.owners = b.owners;
        this.priorities = choices(Arrays.stream(Priority.values()).map(Enum::name).collect(Collectors.toList()),
                values.get("bug.priority"));
        this.statuses = choices(Arrays.stream(Status.values()).map(Enum::name).collect(Collectors.toList()),
                values.get("bug.status"));
        this.focusField = fieldsInError.isEmpty() ? FOCUS_WITHOUT_ERRORS
                : FIELDS.stream().filter(fieldsInError::contains).findFirst().orElse(null);
        this.focusId = "bug.status".equals(focusField) ? "bug.status." + Status.values()[0].name()
                : "stripes-" + new Random().nextInt();
    }

    /** The first value of each request parameter: what a failed save typed. */
    static Map<String, String> firstValues(HttpServletRequest request) {
        Map<String, String> first = new HashMap<>();
        request.getParameterMap().forEach((name, values) -> {
            if (values.length > 0) {
                first.put(name, values[0]);
            }
        });
        return first;
    }

    public String getIdText() { return idText; }

    public String getOpenedOn() { return openedOn; }

    /** The hidden {@code bug} field. */
    public String getBugField() { return values.get("bug"); }

    /**
     * DEV-036 (W5.S5): the version the form shows, as it was posted if it was, else the stored bug's; null
     * for a new bug, which has none to check.
     */
    public String getVersionField() {
        if (bug == null || bug.getId() == null) {
            return null;
        }
        String posted = values.get(SingleBugController.VERSION);
        return posted != null ? posted : bug.getVersion() == null ? null : String.valueOf(bug.getVersion());
    }

    public List<Choice> getComponents() { return components; }

    public List<Choice> getOwners() { return owners; }

    public List<Choice> getPriorities() { return priorities; }

    public List<Choice> getStatuses() { return statuses; }

    public String getDueDate() { return values.get("bug.dueDate"); }

    public String getPercentComplete() { return values.get("bug.percentComplete"); }

    public String getShortDescription() { return values.get("bug.shortDescription"); }

    /** The text area's body: as Stripes wrote it, a line break first, so one the text starts with survives. */
    public String getLongDescriptionBody() {
        String text = values.get("bug.longDescription");
        return text == null ? null : "\n" + text;
    }

    public Integer getBugId() { return bug == null ? null : bug.getId(); }

    public List<Attachment> getAttachments() { return bug == null ? List.of() : bug.getAttachments(); }

    /** Whether the field has an error, so it and its label carry {@code class="error"}. */
    public boolean error(String field) { return fieldsInError.contains(field); }

    /** The element id of the field the cursor starts in, or null for any other field. */
    public String focusId(String field) { return field.equals(focusField) ? focusId : null; }

    /** The script Stripes put after that field to move the cursor there, or null. */
    public String focusScript(String field) {
        if (!field.equals(focusField)) {
            return null;
        }
        return "setTimeout(function(){try{var z=document.getElementById('" + focusId + "');z.focus();"
                + (TEXT_INPUTS.contains(field) ? "z.select();" : "") + "}catch(e){}},1);";
    }

    private static List<Choice> choices(List<String> names, String selected) {
        return names.stream().map(n -> new Choice(n, n, n.equals(selected))).collect(Collectors.toList());
    }

    /** Builds the page for a bug (or none), its fields in error and what was typed. */
    public static final class Builder {

        private final Bug bug;
        private final Set<String> fieldsInError;
        private final Map<String, String> typed;
        private final LegacyDates dates;
        private final Map<String, String> values = new HashMap<>();
        private List<Choice> components = List.of();
        private List<Choice> owners = List.of();

        public Builder(Bug bug, Set<String> fieldsInError, Map<String, String> typed, LegacyDates dates) {
            this.bug = bug;
            this.fieldsInError = fieldsInError;
            this.typed = typed;
            this.dates = dates;
            Locale locale = Locale.getDefault();
            // The id shows what was typed only when it was in error: an id it didn't find, the original left blank.
            values.put("bug", fieldsInError.contains("bug") ? typed.get("bug")
                    : bug == null || bug.getId() == null ? "" : String.valueOf(bug.getId()));
            put("bug.component", idOf(bug == null ? null : bug.getComponent(), Component::getId), null);
            put("bug.owner", idOf(bug == null ? null : bug.getOwner(), Person::getId), null);
            put("bug.priority", bug == null || bug.getPriority() == null ? null : bug.getPriority().name(), Priority.Medium.name());
            put("bug.status", bug == null || bug.getStatus() == null ? null : bug.getStatus().name(), Status.New.name());
            put("bug.dueDate", bug == null || bug.getDueDate() == null ? null
                    : DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(bug.getDueDate()), null);
            put("bug.percentComplete", bug == null || bug.getPercentComplete() == null ? null
                    : new PercentFormatter().print(bug.getPercentComplete(), locale), null);
            put("bug.shortDescription", bug == null ? null : bug.getShortDescription(), null);
            put("bug.longDescription", bug == null ? null : bug.getLongDescription(), null);
            if (typed.get(SingleBugController.VERSION) != null) { // DEV-036: shown again, the version it was opened with
                values.put(SingleBugController.VERSION, typed.get(SingleBugController.VERSION));
            }
        }

        /**
         * The component options, in the order given (by id), with the bug's own if it has since been
         * deleted (DEV-015, BUG-024): the original offered nothing to select, so the first was saved.
         */
        public Builder components(List<Component> all) {
            String selected = values.get("bug.component");
            List<Component> offered = withOwn(all, bug == null ? null : bug.getComponent(), Component::getId);
            offered.sort(Comparator.comparing(Component::getId, Comparator.nullsLast(Comparator.naturalOrder())));
            this.components = offered.stream()
                    .map(c -> new Choice(String.valueOf(c.getId()), c.getName(), String.valueOf(c.getId()).equals(selected)))
                    .collect(Collectors.toList());
            return this;
        }

        /** The owner options, by username as the server's locale sorts them (Stripes' sort="label"). */
        public Builder people(List<Person> all) {
            String selected = values.get("bug.owner");
            Collator collator = Collator.getInstance(Locale.getDefault());
            List<Person> sorted = withOwn(all, bug == null ? null : bug.getOwner(), Person::getId);
            sorted.sort(Comparator.comparing(Person::getUsername, Comparator.nullsLast(collator::compare)));
            this.owners = Collections.unmodifiableList(sorted.stream()
                    .map(p -> new Choice(String.valueOf(p.getId()), p.getUsername(), String.valueOf(p.getId()).equals(selected)))
                    .collect(Collectors.toList()));
            return this;
        }

        private static <T> List<T> withOwn(List<T> all, T own, Function<T, Integer> id) {
            List<T> offered = new ArrayList<>(all);
            if (own != null && id.apply(own) != null && all.stream().noneMatch(t -> id.apply(own).equals(id.apply(t)))) {
                offered.add(own);
            }
            return offered;
        }

        public BugFormPage build() {
            return new BugFormPage(this);
        }

        private void put(String field, String beanValue, String defaultValue) {
            String value;
            if (fieldsInError.contains(field)) {
                value = typed.containsKey(field) ? typed.get(field) : beanValue != null ? beanValue : defaultValue;
            } else {
                value = beanValue != null ? beanValue : defaultValue != null ? defaultValue : typed.get(field);
            }
            values.put(field, value);
        }

        private static <T> String idOf(T entity, Function<T, Integer> id) {
            Integer value = entity == null ? null : id.apply(entity);
            return value == null ? null : String.valueOf(value);
        }
    }
}
