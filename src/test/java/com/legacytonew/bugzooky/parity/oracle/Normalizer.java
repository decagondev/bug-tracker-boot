package com.legacytonew.bugzooky.parity.oracle;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Makes two responses comparable by masking what legitimately differs between runs: session IDs,
 * Stripes' encrypted hidden fields, Stripes-generated element ids, CSRF tokens, and dates the app generated (G3 in
 * docs/quality-strategy.md). Everything else is left exactly as it was, so real differences still show.
 *
 * <p>Dates are recognised in every format the legacy app emits: {@code Date.toString()} (when the
 * request has no Accept-Language, JSTL falls back to it), and the medium style in en-US
 * ({@code Dec 10, 2026}) and en-GB ({@code 10 Dec 2026}, {@code 10 Sept 2026}). A date the app
 * generated (an open date: today, or yesterday if a run crosses midnight) becomes {@code <DATE>}; any
 * other date becomes ISO {@code yyyy-MM-dd}, so a due date compares equal across locales instead of
 * being hidden. Scenarios should therefore use dates far from today (for example 2030-01-15).
 *
 * <p>Normalizing is idempotent: normalizing a normalized text changes nothing.
 */
public final class Normalizer {

    public static final String SESSION = "<SESSION>";
    public static final String ENCRYPTED = "<ENC>";
    public static final String TOKEN = "<TOKEN>";

    /** A bug's version in an edit form's hidden field (DEV-036, W5.S5): it counts saves, which scenarios vary. */
    public static final String VERSION = "<VERSION>";
    public static final String DATE = "<DATE>";
    public static final String GENERATED_ID = "stripes-<ID>";
    public static final String FLASH_KEY = "<FLASH>";

    /** Headers that change on every response and carry no behaviour. */
    private static final Set<String> VOLATILE_HEADERS = Set.of(
            "date", "content-length", "transfer-encoding", "connection", "keep-alive");

    private static final String MONTHS = "(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sept?|Oct|Nov|Dec)";
    private static final Map<String, Integer> MONTH_NUMBER = Map.ofEntries(
            Map.entry("jan", 1), Map.entry("feb", 2), Map.entry("mar", 3), Map.entry("apr", 4),
            Map.entry("may", 5), Map.entry("jun", 6), Map.entry("jul", 7), Map.entry("aug", 8),
            Map.entry("sep", 9), Map.entry("sept", 9), Map.entry("oct", 10), Map.entry("nov", 11),
            Map.entry("dec", 12));

    /** java.util.Date#toString: "Thu Dec 10 04:05:04 GMT 2026" (zone may be "GMT+01:00"). */
    private static final Pattern DATE_TO_STRING = Pattern.compile(
            "\\b(?:Mon|Tue|Wed|Thu|Fri|Sat|Sun) " + MONTHS + " ([ 0-3]?\\d) \\d{2}:\\d{2}:\\d{2} "
                    + "[A-Za-z]{2,5}(?:[+-]\\d{2}:?\\d{2})? (\\d{4})\\b");
    /** Medium style, en-US: "Dec 10, 2026". */
    private static final Pattern MEDIUM_US = Pattern.compile("\\b" + MONTHS + " ([0-3]?\\d), (\\d{4})\\b");
    /** Medium style, en-GB: "10 Dec 2026", "10 Sept 2026". */
    private static final Pattern MEDIUM_GB = Pattern.compile("\\b([0-3]?\\d) " + MONTHS + " (\\d{4})\\b");

    private final Set<LocalDate> generatedDates;
    private final List<Function<String, String>> rules = new ArrayList<>();

    /** Dates the app generated are those equal to one of {@code generatedDates}. */
    public Normalizer(Set<LocalDate> generatedDates) {
        this.generatedDates = Set.copyOf(generatedDates);
        // Sessions: ";jsessionid=..." in URLs, "JSESSIONID=..." in cookies.
        // The id stops at "/" and "=" too (BUG-034): Stripes writes "view;jsessionid=ID/bugzooky/x.jsp".
        rules.add(replace("(?i)(;jsessionid=)[^?#\"'\\s;&<>/=]+", "$1" + SESSION));
        rules.add(replace("(JSESSIONID=)[^;\\s\"]+", "$1" + SESSION));
        // Stripes' encrypted hidden fields, in either attribute order, and in form-encoded bodies.
        rules.add(replace("(name=\"(?:_sourcePage|__fp)\"[^>]*?value=\")[^\"]*(\")", "$1" + ENCRYPTED + "$2"));
        rules.add(replace("(value=\")[^\"]*(\"[^>]*?name=\"(?:_sourcePage|__fp)\")", "$1" + ENCRYPTED + "$2"));
        rules.add(replace("((?:^|[?&])(?:_sourcePage|__fp)=)[^&\\s]+", "$1" + ENCRYPTED));
        // Element ids Stripes generates per request (the focus field: id="stripes--1884593310").
        rules.add(replace("\\bstripes--?\\d+\\b", GENERATED_ID));
        // Stripes' flash-scope key, a random number on redirects that carry a message.
        rules.add(replace("\\b(__fsk=)-?\\d+", "$1" + FLASH_KEY));
        // CSRF tokens (from Wave 4): hidden field, meta tag, or header value.
        rules.add(replace("(name=\"_csrf\"[^>]*?value=\")[^\"]*(\")", "$1" + TOKEN + "$2"));
        rules.add(replace("(name=\"bugs?(?:\\[\\d+\\])?\\.version\"[^>]*?value=\")[^\"]*(\")", "$1" + VERSION + "$2"));
        rules.add(replace("(name=\"_csrf\"[^>]*?content=\")[^\"]*(\")", "$1" + TOKEN + "$2"));
        // Dates, longest format first so "Thu Dec 10 ... 2026" isn't half-matched as a medium date.
        rules.add(dates(DATE_TO_STRING, 1, 2, 3));
        rules.add(dates(MEDIUM_US, 1, 2, 3));
        rules.add(dates(MEDIUM_GB, 2, 1, 3));
    }

    /** Generated dates are today and yesterday by the given clock (a run may cross midnight). */
    public static Normalizer standard(Clock clock) {
        LocalDate today = LocalDate.now(clock);
        return new Normalizer(Set.of(today, today.minusDays(1)));
    }

    public static Normalizer standard() {
        return standard(Clock.systemDefaultZone());
    }

    public String normalize(String text) {
        if (text == null) {
            return null;
        }
        String out = text;
        for (Function<String, String> rule : rules) {
            out = rule.apply(out);
        }
        return out;
    }

    /**
     * Headers with volatile ones removed, names lower-cased and sorted, values normalized.
     * Repeated headers are joined with ", ".
     */
    public Map<String, String> normalizeHeaders(Map<String, List<String>> headers) {
        Map<String, String> out = new TreeMap<>();
        headers.forEach((name, values) -> {
            String key = name.toLowerCase(Locale.ROOT);
            if (!VOLATILE_HEADERS.contains(key) && !key.startsWith(":")) {
                out.put(key, normalize(String.join(", ", values)));
            }
        });
        return out;
    }

    private static Function<String, String> replace(String regex, String replacement) {
        Pattern p = Pattern.compile(regex);
        return s -> p.matcher(s).replaceAll(replacement);
    }

    private Function<String, String> dates(Pattern pattern, int monthGroup, int dayGroup, int yearGroup) {
        return s -> {
            Matcher m = pattern.matcher(s);
            StringBuilder b = new StringBuilder();
            while (m.find()) {
                LocalDate d = toDate(m.group(monthGroup), m.group(dayGroup), m.group(yearGroup));
                String token = d == null ? m.group() : generatedDates.contains(d) ? DATE : d.toString();
                m.appendReplacement(b, Matcher.quoteReplacement(token));
            }
            m.appendTail(b);
            return b.toString();
        };
    }

    private static LocalDate toDate(String month, String day, String year) {
        Integer mm = MONTH_NUMBER.get(month.toLowerCase(Locale.ROOT));
        try {
            return mm == null ? null : LocalDate.of(Integer.parseInt(year), mm, Integer.parseInt(day.trim()));
        } catch (java.time.DateTimeException e) {
            return null; // "31 Feb 2026" is not a date; leave the text alone
        }
    }
}
