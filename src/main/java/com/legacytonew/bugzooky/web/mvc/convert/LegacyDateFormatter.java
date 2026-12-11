package com.legacytonew.bugzooky.web.mvc.convert;

import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.format.Formatter;

/**
 * A date typed into a form, read the way the legacy bug form read it (BHV-025): the steps of Stripes
 * 1.6's {@code DateTypeConverter}, taken from its bytecode, so the same text gives the same date.
 *
 * <p>Reading: trim; turn each run of spaces, commas, slashes, dots and dashes into one space (except
 * after "GMT"); with only two parts, add the current year. Then try, in order, the locale's short,
 * medium and long date patterns (cleaned up the same way), then {@code d MMM yy}, {@code yyyy M d},
 * {@code yyyy MMM d} and {@code EEE MMM dd HH:mm:ss zzz yyyy}, none of them lenient. Like Stripes, a
 * pattern only has to read the start of the text. Showing: the locale's medium date, as the form does.
 */
public class LegacyDateFormatter implements Formatter<Date> {

    private static final Pattern SEPARATORS = Pattern.compile("(?<!GMT)[\\s,/\\.-]+");
    private static final List<String> FIXED_PATTERNS = List.of("d MMM yy", "yyyy M d", "yyyy MMM d", "EEE MMM dd HH:mm:ss zzz yyyy");
    private static final int[] LOCALE_STYLES = {DateFormat.SHORT, DateFormat.MEDIUM, DateFormat.LONG};

    @Override
    public String print(Date date, Locale locale) {
        return DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(date);
    }

    @Override
    public Date parse(String text, Locale locale) throws ParseException {
        String input = clean(text, locale);
        for (String pattern : patterns(locale)) {
            SimpleDateFormat format = new SimpleDateFormat(pattern, locale);
            format.setLenient(false);
            try {
                return format.parse(input);
            } catch (ParseException e) {
                // try the next one, as Stripes did
            }
        }
        throw new ParseException("Not a date: " + text, 0);
    }

    static List<String> patterns(Locale locale) {
        List<String> patterns = new ArrayList<>();
        for (int style : LOCALE_STYLES) {
            patterns.add(clean(((SimpleDateFormat) DateFormat.getDateInstance(style, locale)).toPattern(), locale));
        }
        patterns.addAll(FIXED_PATTERNS);
        return patterns;
    }

    static String clean(String text, Locale locale) {
        String cleaned = SEPARATORS.matcher(text.trim()).replaceAll(" ");
        return cleaned.chars().filter(c -> c == ' ').count() == 1
                ? cleaned + " " + Calendar.getInstance(locale).get(Calendar.YEAR)
                : cleaned;
    }
}
