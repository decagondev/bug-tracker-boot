package com.legacytonew.bugzooky.parity.driver;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * The single-bug form as text, the way a user types it ("150%", "Dec 31, 2026"). Built by scenarios
 * ({@code BugForm.edit(1).percentComplete("150%")}) and returned by {@link BugDriver#open(int)}.
 */
public final class BugForm {

    private final Integer bugId;
    private final Map<Field, String> values;

    private BugForm(Integer bugId, Map<Field, String> values) {
        this.bugId = bugId;
        this.values = values;
    }

    public static BugForm create() {
        return new BugForm(null, new EnumMap<>(Field.class));
    }

    public static BugForm edit(int bugId) {
        return new BugForm(bugId, new EnumMap<>(Field.class));
    }

    /** Returns a copy with one field set (an empty string clears it). */
    public BugForm with(Field field, String value) {
        Map<Field, String> copy = new EnumMap<>(Field.class);
        copy.putAll(values);
        copy.put(field, value);
        return new BugForm(bugId, copy);
    }

    public BugForm shortDescription(String value) { return with(Field.SHORT_DESCRIPTION, value); }

    public BugForm longDescription(String value) { return with(Field.LONG_DESCRIPTION, value); }

    public BugForm percentComplete(String value) { return with(Field.PERCENT_COMPLETE, value); }

    public BugForm dueDate(String value) { return with(Field.DUE_DATE, value); }

    public BugForm priority(String value) { return with(Field.PRIORITY, value); }

    /** Empty for a new bug. */
    public Optional<Integer> bugId() {
        return Optional.ofNullable(bugId);
    }

    /** The fields this form sets (for an edit, only the changed ones; from {@code open}, all of them). */
    public Map<Field, String> values() {
        return Collections.unmodifiableMap(values);
    }

    public Optional<String> value(Field field) {
        return Optional.ofNullable(values.get(field));
    }

    @Override
    public String toString() {
        return (bugId == null ? "new bug " : "bug " + bugId + " ") + values;
    }
}
