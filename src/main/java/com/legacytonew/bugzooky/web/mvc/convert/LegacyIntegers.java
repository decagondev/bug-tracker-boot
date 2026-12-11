package com.legacytonew.bugzooky.web.mvc.convert;

import java.text.NumberFormat;
import java.text.ParsePosition;
import java.util.Currency;
import java.util.Locale;

/**
 * A whole number, read the way Stripes 1.6's {@code IntegerTypeConverter} read one (the admin page's delete
 * boxes, BHV-038): trim; remove the locale's currency symbol ("$" for a locale without a country) and trim
 * again; "(5)" means "-5"; then the locale's integer format must read the whole text, so "1,000" is 1000 in
 * English and "3.0" is not a number; and it must fit an {@code int}.
 */
public final class LegacyIntegers {

    /** What reading a value gave: a number, or why not. */
    public sealed interface Read permits Number, NotANumber, OutOfRange {
    }

    public record Number(int value) implements Read {
    }

    public record NotANumber() implements Read {
    }

    public record OutOfRange() implements Read {
    }

    private LegacyIntegers() {
    }

    public static Read read(String text, Locale locale) {
        String input = text.trim().replace(currencySymbol(locale), "").trim();
        if (input.startsWith("(") && input.endsWith(")")) {
            input = "-" + input.substring(1, input.length() - 1);
        }
        ParsePosition position = new ParsePosition(0);
        java.lang.Number number = NumberFormat.getIntegerInstance(locale).parse(input, position);
        if (number == null || position.getIndex() != input.length()) {
            return new NotANumber();
        }
        long value = number.longValue();
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            return new OutOfRange();
        }
        return new Number((int) value);
    }

    private static String currencySymbol(Locale locale) {
        String country = locale.getCountry();
        return country == null || country.isEmpty() ? "$" : Currency.getInstance(locale).getSymbol(locale);
    }
}
