package com.legacytonew.bugzooky.web.mvc.convert;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;

import net.sourceforge.stripes.validation.DateTypeConverter;
import net.sourceforge.stripes.validation.ValidationError;
import org.junit.jupiter.api.Test;

/**
 * {@link LegacyDateFormatter} against Stripes 1.6's {@code DateTypeConverter}, side by side: the same date
 * for the same text, and an error exactly where Stripes reported one, in many locales.
 */
class LegacyDateParityTest {

    private static final List<String> INPUTS = List.of("31/12/2026", "2026-12-31", "31 Dec 2026", "31-Dec-2026", "Dec 31, 2026",
            "12/31/2026", "31.12.2026", "31/12/26", "31/12", "1/2", "Feb 30, 2026", "30/02/2026", "31 December 2026",
            "December 31, 2026", "2026 12 31", "2026/Dec/31", "31 Dez 2026", "31 déc. 2026", "31/12/2026xyz", "31/12/2026 10:00",
            "garbage", "1", "2026", "  31 / 12 / 2026  ", "31,,12,,2026", "Thu Dec 31 00:00:00 GMT 2026",
            "Thu Dec 31 00:00:00 GMT+01:00 2026", "2026年12月31日", "31-12", "0/0/0", "99/99/9999", "-1/1/2026", "31 12 2026 extra words",
            "١٢/٣١/٢٠٢٦", "Sat, 31 Dec 2026");

    private static final List<Locale> LOCALES = List.of(Locale.UK, Locale.US, Locale.FRANCE, Locale.GERMANY, Locale.JAPAN,
            Locale.ENGLISH, Locale.forLanguageTag("de-CH"), Locale.forLanguageTag("ar-EG"), Locale.forLanguageTag("hi-IN"),
            Locale.forLanguageTag("th-TH"), Locale.forLanguageTag("nl-NL"));

    /** Stripes' converter with no message bundle, as in the app (StripesResources has neither key). */
    private static DateTypeConverter stripes(Locale locale) {
        DateTypeConverter converter = new DateTypeConverter() {
            @Override
            protected String getResourceString(String key) {
                throw new MissingResourceException("none", "StripesResources", key);
            }
        };
        converter.setLocale(locale);
        return converter;
    }

    private record Result(Date value, boolean error) {
    }

    @Test
    void datesReadTheSameInEveryLocale() {
        LegacyDateFormatter spring = new LegacyDateFormatter();
        int compared = 0;
        for (Locale locale : LOCALES) {
            DateTypeConverter legacy = stripes(locale);
            for (String input : INPUTS) {
                Collection<ValidationError> errors = new ArrayList<>();
                Date value = legacy.convert(input.trim(), Date.class, errors); // Stripes trims before converting
                Result expected = new Result(errors.isEmpty() ? value : null, !errors.isEmpty());
                Result actual;
                try {
                    actual = new Result(spring.parse(input, locale), false);
                } catch (java.text.ParseException e) {
                    actual = new Result(null, true);
                }
                assertThat(actual).as("'%s' in %s", input, locale).isEqualTo(expected);
                compared++;
            }
        }
        assertThat(compared).isEqualTo(LOCALES.size() * INPUTS.size());
    }

    @Test
    void theCommonCasesReadAsTheMatrixSays() throws Exception {
        // BHV-025, in the server locale the app runs with (en-GB).
        LegacyDateFormatter spring = new LegacyDateFormatter();
        Date newYearsEve = new GregorianCalendar(2026, Calendar.DECEMBER, 31).getTime();
        assertThat(spring.parse("31/12/2026", Locale.UK)).isEqualTo(newYearsEve);
        assertThat(spring.parse("2026-12-31", Locale.UK)).isEqualTo(newYearsEve);
        assertThat(spring.print(newYearsEve, Locale.UK)).isEqualTo("31 Dec 2026");
        for (String refused : List.of("Dec 31, 2026", "12/31/2026", "Feb 30, 2026", "garbage")) {
            assertThat(org.assertj.core.api.Assertions.catchThrowable(() -> spring.parse(refused, Locale.UK)))
                    .as(refused).isInstanceOf(java.text.ParseException.class);
        }
        assertThat(spring.parse("1/2", Locale.UK)).as("the year is added")
                .isEqualTo(new GregorianCalendar(Calendar.getInstance(Locale.UK).get(Calendar.YEAR), Calendar.FEBRUARY, 1).getTime());
    }
}
