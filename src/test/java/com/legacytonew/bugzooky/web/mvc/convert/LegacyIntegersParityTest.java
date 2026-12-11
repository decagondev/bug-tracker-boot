package com.legacytonew.bugzooky.web.mvc.convert;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import net.sourceforge.stripes.validation.IntegerTypeConverter;
import net.sourceforge.stripes.validation.ScopedLocalizableError;
import net.sourceforge.stripes.validation.ValidationError;
import org.junit.jupiter.api.Test;

/**
 * {@link LegacyIntegers} against Stripes 1.6's {@code IntegerTypeConverter}, which read the admin page's
 * delete boxes (W3.S9): the same text gives the same number, or the same kind of error, in every locale tried.
 */
class LegacyIntegersParityTest {

    private static final List<String> INPUTS = List.of("0", "3", " 3 ", "03", "-1", "+3", "3.0", "3.5", "3,0", "1,000",
            "1.000", "1 000", "1 000", "1 000", "1'000", "(5)", "( 5 )", "(5", "$3", "3$", "£3", "€3", "¥3", "CHF 3",
            "1e2", "0x3", "abc", "3abc", "<b>", "０", "٥", "१", "2147483647", "2147483648", "-2147483648",
            "-2147483649", "99999999999", "9999999999999999999999", "--3", "-", "$", "()", "3-", "3%", ".5", "5.");

    private static final List<Locale> LOCALES = List.of(Locale.US, Locale.UK, Locale.FRANCE, Locale.GERMANY,
            Locale.JAPAN, Locale.ENGLISH, Locale.forLanguageTag("de-CH"), Locale.forLanguageTag("ar-EG"),
            Locale.forLanguageTag("hi-IN"), Locale.forLanguageTag("fr-CH"));

    /** "number", or the error's key, the way Stripes would report it. */
    private static String legacy(String input, Locale locale) {
        IntegerTypeConverter converter = new IntegerTypeConverter();
        converter.setLocale(locale);
        Collection<ValidationError> errors = new ArrayList<>();
        Integer value = converter.convert(input.trim(), Integer.class, errors); // Stripes trims before converting
        if (errors.isEmpty()) {
            return "number " + value;
        }
        String key = ((ScopedLocalizableError) errors.iterator().next()).getMessageKey();
        return key.endsWith("outOfRange") ? "out of range" : "not a number";
    }

    private static String spring(String input, Locale locale) {
        LegacyIntegers.Read read = LegacyIntegers.read(input, locale);
        if (read instanceof LegacyIntegers.Number number) {
            return "number " + number.value();
        }
        return read instanceof LegacyIntegers.OutOfRange ? "out of range" : "not a number";
    }

    @Test
    void readsLikeStripesInEveryLocale() {
        int compared = 0;
        for (Locale locale : LOCALES) {
            for (String input : INPUTS) {
                assertThat(spring(input, locale)).as("'%s' in %s", input, locale).isEqualTo(legacy(input, locale));
                compared++;
            }
        }
        assertThat(compared).isEqualTo(INPUTS.size() * LOCALES.size());
    }

    @Test
    void theCasesTheOriginalShowedInEnglish() {
        assertThat(spring("1,000", Locale.UK)).isEqualTo("number 1000");
        assertThat(spring("3,0", Locale.UK)).isEqualTo("number 30");
        assertThat(spring("０", Locale.UK)).as("a full-width zero").isEqualTo("number 0");
        assertThat(spring("(2)", Locale.UK)).isEqualTo("number -2");
        assertThat(spring("3.0", Locale.UK)).isEqualTo("not a number");
        assertThat(spring("+3", Locale.UK)).isEqualTo("not a number");
        assertThat(spring("99999999999", Locale.UK)).isEqualTo("out of range");
    }
}
