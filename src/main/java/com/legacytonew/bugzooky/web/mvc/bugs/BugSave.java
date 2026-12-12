package com.legacytonew.bugzooky.web.mvc.bugs;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.IntFunction;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.web.mvc.convert.EntityIdConverter;
import com.legacytonew.bugzooky.web.mvc.convert.LegacyDateFormatter;
import org.springframework.beans.MutablePropertyValues;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.core.convert.ConversionService;
import org.springframework.validation.BindingResult;
import org.springframework.validation.DataBinder;
import org.springframework.validation.Validator;
import org.springframework.web.util.HtmlUtils;

/**
 * Reads a posted bug form the way {@code SingleBugActionBean} did, without its side effects: which bug,
 * the new values and the errors, with Stripes' messages and its rules for them (BHV-023…BHV-025,
 * BHV-051, BHV-052). Nothing is changed here; the caller saves only a post with no errors.
 *
 * <p>Stripes' rules kept: a field's first value counts, trimmed, and a blank one is nothing; a field the
 * post leaves out keeps the bug's value; an unknown id is no bug (a new one), no component or no owner;
 * Short and Long Description are required in the post itself; Percent Complete must be 0 to 100 %, but
 * only once it is a number; each field has at most one error. A Spring {@code DataBinder} with the W3.S3
 * converters binds it, and Bean Validation checks {@link BugForm}'s constraints (W4.S3): a required field
 * the post leaves out is bound as blank, so the stored value can't stand in for it; any other field the
 * post leaves out isn't checked; and a value that didn't convert keeps only its conversion error.
 */
final class BugSave {

    static final Map<String, String> LABELS = Map.of("component", "Component", "owner", "Assigned To", "priority",
            "Priority", "status", "Status", "dueDate", "Due Date", "percentComplete", "Percent Complete", "shortDescription",
            "Short Description", "longDescription", "Long Description");
    private static final Set<String> REQUIRED = Set.of("shortDescription", "longDescription");
    private static final String PREFIX = "bug.";

    private final ConversionService conversions;
    private final EntityIdConverter<Bug> bugIds;
    private final ComponentService components;
    private final PersonService people;
    private final Validator validator;

    BugSave(ConversionService conversions, EntityIdConverter<Bug> bugIds, ComponentService components, PersonService people,
            Validator validator) {
        this.validator = validator;
        this.conversions = conversions;
        this.bugIds = bugIds;
        this.components = components;
        this.people = people;
    }

    /**
     * @param bug the stored bug the post names, or null for a new one
     * @param errors by the field's name in the form, sorted as Stripes listed them; empty if it can be saved
     */
    record Result(Bug bug, BugForm form, SortedMap<String, String> errors) {

        /** The bug as the form shows it again: the stored one's id, open date and files, with the new values. */
        Bug preview() {
            Bug preview = new Bug();
            if (bug != null) {
                preview.setId(bug.getId());
                preview.setOpenDate(bug.getOpenDate());
                bug.getAttachments().forEach(preview::addAttachment);
            }
            form.applyTo(preview);
            return preview;
        }
    }

    Result read(Map<String, String[]> params) {
        SortedMap<String, String> errors = new TreeMap<>();
        Bug bug = null;
        String id = first(params, "bug");
        if (id != null) {
            try {
                bug = bugIds.convert(id);
            } catch (IllegalArgumentException e) {
                errors.put("bug", HtmlUtils.htmlEscape(e.getMessage()));
            }
        }
        BugForm form = BugForm.of(bug);
        MutablePropertyValues posted = new MutablePropertyValues();
        for (String property : BugForm.PROPERTIES) {
            String value = first(params, PREFIX + property);
            if (value != null && !keepsDeletedValue(bug, property, value.trim(), components, people)) {
                posted.add(property, value.trim());
            } else if (value == null && REQUIRED.contains(property)) {
                posted.add(property, "");
            }
        }

        DataBinder binder = new DataBinder(form, "bug");
        binder.setConversionService(conversions);
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
        binder.addCustomFormatter(new LegacyDateFormatter(), "dueDate");
        binder.setAllowedFields(BugForm.PROPERTIES.toArray(new String[0]));
        binder.setValidator(validator);
        binder.bind(posted);
        binder.validate();
        BindingResult binding = binder.getBindingResult();
        for (var e : binding.getFieldErrors()) {
            // Stripes checked only what was posted: a stored value the post leaves out stands, valid or not.
            // Spring's validator adds no violation to a field that failed to convert, so each has one error.
            if (e.isBindingFailure() || posted.contains(e.getField())) {
                errors.put(PREFIX + e.getField(),
                        e.isBindingFailure() ? conversionMessage(e.getField(), e.getRejectedValue()) : e.getDefaultMessage());
            }
        }
        return new Result(bug, form, errors);
    }

    /**
     * DEV-015 (BUG-024): the edit form offers a component or owner that has since been deleted, still
     * selected; posted back unchanged, the bug keeps it. The original found no such id and dropped it.
     */
    static boolean keepsDeletedValue(Bug bug, String property, String value, ComponentService components, PersonService people) {
        if (bug == null) {
            return false;
        }
        if ("component".equals(property) && bug.getComponent() != null) {
            return isDeleted(bug.getComponent().getId(), value, components::find);
        }
        if ("owner".equals(property) && bug.getOwner() != null) {
            return isDeleted(bug.getOwner().getId(), value, people::find);
        }
        return false;
    }

    private static boolean isDeleted(Integer current, String value, IntFunction<Optional<?>> find) {
        return current != null && value.equals(String.valueOf(current)) && find.apply(current).isEmpty();
    }

    /** Stripes' message for a value that didn't convert, with the value escaped (DEV-016). */
    static String conversionMessage(String property, Object rejected) {
        String value = HtmlUtils.htmlEscape(String.valueOf(rejected));
        switch (property) {
            case "component":
                return "The number " + value + " is not a valid Component ID";
            case "owner":
                return "The number " + value + " is not a valid Person ID";
            case "priority":
            case "status":
                return "The value \"" + value + "\" is not a valid value for field " + LABELS.get(property);
            case "dueDate":
                return "The value (" + value + ") entered in field Due Date must be a valid date";
            default:
                return "The value (" + value + ") entered in field " + LABELS.get(property) + " must be a valid number";
        }
    }

    private static String first(Map<String, String[]> params, String name) {
        String[] values = params.get(name);
        return values == null || values.length == 0 ? null : values[0];
    }
}
