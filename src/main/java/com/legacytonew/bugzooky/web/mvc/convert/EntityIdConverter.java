package com.legacytonew.bugzooky.web.mvc.convert;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.IntFunction;

import org.springframework.core.convert.converter.Converter;

/**
 * Binds a bug, component or person to a form field by its id, like the legacy Stripes type converters
 * and formatters ({@code BugTypeConverter} and {@code BugFormatter}, and so on). Reading: blank text is
 * nothing, as Stripes never converted a blank value; otherwise the trimmed text (Stripes trims first) is
 * parsed as an int; an id with no match is nothing, not an error (BHV-052); text that isn't a number is
 * an error (BHV-051). Writing ({@link #print}): the id, or "" when there is none.
 *
 * <p>A {@link Converter}, not a Spring {@code Formatter}: Spring refuses a formatter that reads to null.
 */
public class EntityIdConverter<T> implements Converter<String, T> {

    private final String kind;
    private final IntFunction<Optional<T>> find;
    private final Function<T, Integer> id;

    public EntityIdConverter(String kind, IntFunction<Optional<T>> find, Function<T, Integer> id) {
        this.kind = kind;
        this.find = find;
        this.id = id;
    }

    /**
     * @throws IllegalArgumentException when the text isn't a whole number; Spring records that as a
     *         type mismatch on the field
     */
    @Override
    public T convert(String text) {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        int value;
        try {
            value = Integer.valueOf(trimmed);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("The number " + trimmed + " is not a valid " + kind + " ID", e);
        }
        return find.apply(value).orElse(null);
    }

    public String print(T entity) {
        Integer value = entity == null ? null : id.apply(entity);
        return value == null ? "" : String.valueOf(value);
    }
}
