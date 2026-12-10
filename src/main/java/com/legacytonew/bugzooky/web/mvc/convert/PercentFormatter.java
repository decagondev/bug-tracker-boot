package com.legacytonew.bugzooky.web.mvc.convert;

import java.text.NumberFormat;
import java.text.ParseException;
import java.text.ParsePosition;
import java.util.Currency;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.format.Formatter;

/**
 * A percentage, the way the legacy bug form read and showed one (BHV-024): the steps of Stripes 1.6's
 * {@code PercentageTypeConverter} and its percentage formatter, so the same text gives the same number.
 *
 * <p>Reading: trim; remove the locale's currency symbol ("$" for a locale without a country) and trim
 * again; "(5)" means "-5"; add a "%" if the text doesn't end with one, so "50" is 50 %; close up spaces
 * before the "%"; then the locale's percent format must read the whole text. The result is a
 * {@code Float}, 0.5 for 50 %. Showing: the locale's percent format, whole percents, without grouping
 * (Stripes' "plain" pattern).
 */
public class PercentFormatter implements Formatter<Float> {

    private static final Pattern SPACES_BEFORE_PERCENT = Pattern.compile("[\\s]+%");

    @Override
    public String print(Float fraction, Locale locale) {
        NumberFormat format = NumberFormat.getPercentInstance(locale);
        format.setGroupingUsed(false); // Stripes' default "plain" pattern: 1235%, not 1,235%
        return format.format(fraction);
    }

    @Override
    public Float parse(String text, Locale locale) throws ParseException {
        String input = preprocess(text, locale);
        ParsePosition position = new ParsePosition(0);
        Number number = NumberFormat.getPercentInstance(locale).parse(input, position);
        if (number == null || position.getIndex() != input.length()) {
            throw new ParseException("Not a percentage: " + text, position.getErrorIndex());
        }
        return number.floatValue();
    }

    static String preprocess(String text, Locale locale) {
        String input = text.trim().replace(currencySymbol(locale), "").trim();
        if (input.startsWith("(") && input.endsWith(")")) {
            input = "-" + input.substring(1, input.length() - 1);
        }
        if (!input.endsWith("%")) {
            input = input + "%";
        }
        return SPACES_BEFORE_PERCENT.matcher(input).replaceAll("%");
    }

    private static String currencySymbol(Locale locale) {
        String country = locale.getCountry();
        return country == null || country.isEmpty() ? "$" : Currency.getInstance(locale).getSymbol(locale);
    }
}
