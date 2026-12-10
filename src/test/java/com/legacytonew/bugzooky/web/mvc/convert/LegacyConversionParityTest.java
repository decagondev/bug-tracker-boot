package com.legacytonew.bugzooky.web.mvc.convert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import net.sourceforge.stripes.examples.bugzooky.ext.BugTypeConverter;
import net.sourceforge.stripes.examples.bugzooky.ext.ComponentTypeConverter;
import net.sourceforge.stripes.examples.bugzooky.ext.PersonFormatter;
import net.sourceforge.stripes.examples.bugzooky.ext.PersonTypeConverter;
import net.sourceforge.stripes.format.NumberFormatter;
import net.sourceforge.stripes.validation.PercentageTypeConverter;
import net.sourceforge.stripes.validation.TypeConverter;
import net.sourceforge.stripes.validation.ValidationError;
import org.junit.jupiter.api.Test;
import org.springframework.format.Formatter;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * The Spring formatters (W3.S3) against the legacy Stripes converters and formatters they replace, run
 * side by side on the same inputs: the same value for the same text, an error exactly where the legacy
 * one reported an error, and the same text back.
 */
class LegacyConversionParityTest {

    /** What a person might type into an id field, a percentage field, or a crafted request. */
    private static final List<String> ID_INPUTS = List.of("", "   ", "0", "1", "4", "5", "99", "-1", "+1", "01", " 1 ", "1 ",
            "abc", "1.0", "1e1", "0x1", "2147483647", "2147483648", "-2147483649", "\u0661", "1 2", "١٢");

    private static final List<String> PERCENT_INPUTS = List.of("", "  ", "50%", "50", "50 %", " 50 ", "0", "0%", "100", "100%",
            "1.5", "1.5%", "1,5", "1,5%", "150%", "150", "-5%", "-5", "(5)", "(5%)", "abc", "%50", "50%%", "5,000%",
            "5.000%", "1e2", "$50", "£50", "€50", "50$", "50\u00a0%", "50\u202f%", "0.5", ".5", "50.%", "+50%",
            "\u0665\u0660%", "12abc", "1 000%");

    private static final List<Locale> LOCALES = List.of(Locale.US, Locale.UK, Locale.FRANCE, Locale.GERMANY,
            Locale.JAPAN, Locale.ENGLISH, Locale.forLanguageTag("de-CH"), Locale.forLanguageTag("ar-EG"),
            Locale.forLanguageTag("hi-IN"));

    /** Stripes trims a value before converting it, and never converts a blank one. */
    private static String asStripesBinds(String input) {
        String trimmed = input.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record Result(Object value, boolean error) {
    }

    private static <T> Result legacy(TypeConverter<T> converter, String input, Class<T> type) {
        if (asStripesBinds(input) == null) {
            return new Result(null, false); // Stripes doesn't call the converter
        }
        Collection<ValidationError> errors = new ArrayList<>();
        T value = converter.convert(asStripesBinds(input), type, errors);
        return new Result(value, !errors.isEmpty());
    }

    private static <T> Result spring(Formatter<T> formatter, String input, Locale locale) {
        try {
            return new Result(formatter.parse(input, locale), false);
        } catch (Exception e) {
            return new Result(null, true);
        }
    }

    private static <T> void sameIdConversion(TypeConverter<T> legacy, EntityIdConverter<T> spring, Class<T> type) {
        for (String input : ID_INPUTS) {
            Result actual;
            try {
                actual = new Result(spring.convert(input), false);
            } catch (IllegalArgumentException e) {
                actual = new Result(null, true);
            }
            assertThat(actual).as("'%s'", input).isEqualTo(legacy(legacy, input, type));
        }
    }

    @Test
    void bugIdsReadTheSame() {
        BugService service = mock(BugService.class);
        Bug bug = new Bug();
        bug.setId(1);
        when(service.find(anyInt())).thenReturn(Optional.empty());
        when(service.find(1)).thenReturn(Optional.of(bug));
        when(service.find(0)).thenReturn(Optional.of(bug));
        BugTypeConverter legacy = new BugTypeConverter();
        ReflectionTestUtils.setField(legacy, "bugService", service);

        sameIdConversion(legacy, new EntityIdConverter<>("Bug", service::find, Bug::getId), Bug.class);
    }

    @Test
    void componentIdsReadTheSame() {
        ComponentService service = mock(ComponentService.class);
        Component component = new Component("Core");
        when(service.find(anyInt())).thenReturn(Optional.empty());
        when(service.find(4)).thenReturn(Optional.of(component));
        ComponentTypeConverter legacy = new ComponentTypeConverter();
        ReflectionTestUtils.setField(legacy, "componentService", service);

        sameIdConversion(legacy, new EntityIdConverter<>("Component", service::find, Component::getId), Component.class);
    }

    @Test
    void personIdsReadTheSame() {
        PersonService service = mock(PersonService.class);
        Person person = new Person("scooby", "x", "Scooby", "Doo", "s@d.tv");
        when(service.find(anyInt())).thenReturn(Optional.empty());
        when(service.find(1)).thenReturn(Optional.of(person));
        PersonTypeConverter legacy = new PersonTypeConverter();
        ReflectionTestUtils.setField(legacy, "personService", service);

        sameIdConversion(legacy, new EntityIdConverter<>("Person", service::find, Person::getId), Person.class);
    }

    @Test
    void idsPrintTheSame() {
        Bug bug = new Bug();
        EntityIdConverter<Bug> spring = new EntityIdConverter<>("Bug", id -> Optional.empty(), Bug::getId);
        var legacy = new net.sourceforge.stripes.examples.bugzooky.ext.BugFormatter();

        assertThat(spring.print(bug)).isEqualTo(legacy.format(bug)).isEmpty();
        bug.setId(3);
        assertThat(spring.print(bug)).isEqualTo(legacy.format(bug)).isEqualTo("3");
        assertThat(spring.print(null)).isEqualTo(legacy.format(null)).isEmpty();
    }

    @Test
    void percentagesReadTheSameInEveryLocale() {
        PercentFormatter spring = new PercentFormatter();
        int compared = 0;
        for (Locale locale : LOCALES) {
            PercentageTypeConverter legacy = new PercentageTypeConverter();
            legacy.setLocale(locale);
            for (String input : PERCENT_INPUTS) {
                if (asStripesBinds(input) == null) {
                    // Neither converts a blank value: Stripes skips it, Spring's formatter support reads null.
                    compared++;
                    continue;
                }
                Collection<ValidationError> errors = new ArrayList<>();
                Number value = legacy.convert(asStripesBinds(input), Float.class, errors);
                Result expected = new Result(errors.isEmpty() ? value : null, !errors.isEmpty());
                assertThat(spring(spring, input, locale)).as("'%s' in %s", input, locale).isEqualTo(expected);
                compared++;
            }
        }
        assertThat(compared).isEqualTo(LOCALES.size() * PERCENT_INPUTS.size());
    }

    @Test
    void theCommonCasesReadAsTheMatrixSays() {
        // BHV-024, in the server locale the app runs with (en-GB).
        PercentFormatter spring = new PercentFormatter();
        assertThat(spring(spring, "50%", Locale.UK).value()).isEqualTo(0.5f);
        assertThat(spring(spring, "50", Locale.UK).value()).isEqualTo(0.5f);
        assertThat(spring(spring, "150%", Locale.UK).value()).isEqualTo(1.5f);
        assertThat(spring(spring, "abc", Locale.UK).error()).isTrue();
    }

    @Test
    void percentagesPrintTheSameInEveryLocale() {
        PercentFormatter spring = new PercentFormatter();
        List<Float> values = List.of(0f, 0.5f, 0.015f, 0.005f, 0.025f, 1f, 1.5f, 0.333f, 0.9999f, -0.05f, 12.345f);
        for (Locale locale : LOCALES) {
            NumberFormatter legacy = new NumberFormatter();
            legacy.setFormatType("percentage");
            legacy.setLocale(locale);
            legacy.init();
            for (Float value : values) {
                assertThat(spring.print(value, locale)).as("%s in %s", value, locale).isEqualTo(legacy.format(value));
            }
        }
        assertThat(spring.print(0.015f, Locale.UK)).as("BHV-024: 1.5 shows as 1%").isEqualTo("1%");
    }

    @Test
    void namesAreWrittenTheSame() {
        PersonNames spring = new PersonNames();
        List<Person> people = List.of(new Person("scooby", "x", "Scooby", "Doo", "s@d.tv"),
                new Person(null, null, null, null, null), new Person("u", "p", "First", null, "e@x.tv"),
                // BUG-032: these broke the legacy formatter until DEV-020.
                new Person("$1", "p", "Ca$h", "Back\\slash", "a$b@c.tv"), new Person("u", "p", "${x}", "\\", "e"));
        for (Person person : people) {
            for (String pattern : new String[] {"%F %L", "%L, %F (%U)", "%E", "%U%U", "%X %F", "", "100% %F", null}) {
                PersonFormatter legacy = new PersonFormatter();
                legacy.setFormatType("full");
                legacy.setFormatPattern(pattern);
                assertThat(spring.full(person, pattern)).as("%s with %s", person, pattern).isEqualTo(legacy.format(person));
            }
            PersonFormatter legacyShort = new PersonFormatter();
            legacyShort.setFormatType("short");
            assertThat(spring.shortName(person)).isEqualTo(legacyShort.format(person));
        }
        PersonFormatter legacy = new PersonFormatter();
        legacy.setFormatType("full");
        assertThat(spring.full(null, "%F")).isEqualTo(legacy.format(null)).isEmpty();
    }
}
