package com.legacytonew.bugzooky.web.mvc.convert;

import java.util.Set;

import org.springframework.format.AnnotationFormatterFactory;
import org.springframework.format.Parser;
import org.springframework.format.Printer;

/** Puts {@link PercentFormatter} on {@link Percent} fields. */
public class PercentFormatterFactory implements AnnotationFormatterFactory<Percent> {

    private static final PercentFormatter FORMATTER = new PercentFormatter();

    @Override
    public Set<Class<?>> getFieldTypes() {
        return Set.of(Float.class, float.class);
    }

    @Override
    public Printer<?> getPrinter(Percent annotation, Class<?> fieldType) {
        return FORMATTER;
    }

    @Override
    public Parser<?> getParser(Percent annotation, Class<?> fieldType) {
        return FORMATTER;
    }
}
