package com.legacytonew.bugzooky.parity.driver.html;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.legacytonew.bugzooky.parity.driver.Field;
import com.legacytonew.bugzooky.parity.driver.FieldError;
import com.legacytonew.bugzooky.parity.driver.Outcome;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.support.Page;
import org.jsoup.nodes.Element;

/** Reads the legacy pages: which screen, which errors, field names, dates. */
final class LegacyPages {

    private static final Map<String, Screen> TITLES = Map.of(
            "Bugzooky - Login", Screen.LOGIN,
            "Bugzooky - Register", Screen.REGISTER,
            "Bugzooky - Bug List", Screen.BUG_LIST,
            "Bugzooky - Add/Edit Bug", Screen.BUG_FORM,
            "Bugzooky - Bulk Add/Edit Bugs", Screen.BULK_FORM,
            "Bugzooky - Administer Bugzooky", Screen.ADMIN,
            "Bugzooky - Thank You For Using Bugzooky", Screen.EXIT);

    private static final Map<String, Field> FIELDS = new LinkedHashMap<>();

    static {
        FIELDS.put("username", Field.USERNAME);
        FIELDS.put("password", Field.PASSWORD);
        FIELDS.put("confirmPassword", Field.CONFIRM_PASSWORD);
        FIELDS.put("firstName", Field.FIRST_NAME);
        FIELDS.put("lastName", Field.LAST_NAME);
        FIELDS.put("email", Field.EMAIL);
        FIELDS.put("shortDescription", Field.SHORT_DESCRIPTION);
        FIELDS.put("longDescription", Field.LONG_DESCRIPTION);
        FIELDS.put("component", Field.COMPONENT);
        FIELDS.put("owner", Field.OWNER);
        FIELDS.put("priority", Field.PRIORITY);
        FIELDS.put("status", Field.STATUS);
        FIELDS.put("dueDate", Field.DUE_DATE);
        FIELDS.put("percentComplete", Field.PERCENT_COMPLETE);
        FIELDS.put("name", Field.COMPONENT_NAME);
    }

    /** The {@code Date.toString()} form JSTL falls back to when the request has no Accept-Language. */
    private static final DateTimeFormatter DATE_TO_STRING =
            DateTimeFormatter.ofPattern("EEE MMM dd HH:mm:ss zzz yyyy", Locale.US);

    private LegacyPages() {
    }

    static Screen screen(Page page) {
        if (page.status() == 404) {
            return Screen.NOT_FOUND;
        }
        if (page.status() >= 500) {
            return Screen.ERROR;
        }
        if (page.doc().selectFirst("h1:containsOwn(Stripes validation error report)") != null) {
            // Stripes' developer page for a post it can't send back to a form (BHV-015); HTTP 200.
            return Screen.ERROR;
        }
        String title = Optional.ofNullable(page.doc().selectFirst("title")).map(Element::text).orElse("");
        Screen screen = TITLES.get(title);
        if (screen == null) {
            throw new AssertionError("Unknown legacy page (title '" + title + "'): " + page);
        }
        return screen;
    }

    /**
     * What the user sees: the screen; field errors (from the error list, tied to a field by the label
     * they name, and inline errors printed next to a field); other messages; the fields asked for;
     * who is signed in; and the bug shown.
     */
    static Outcome outcome(Page page) {
        Screen screen = screen(page);
        if (screen == Screen.NOT_FOUND || screen == Screen.ERROR) {
            return Outcome.on(screen);
        }
        Map<String, Field> labels = labels(page);
        List<FieldError> fieldErrors = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        // Inline errors: Stripes' per-field errors tag prints them in the field's cell (register step 1).
        for (Element span : page.doc().select("td > span[style*=#b72222]")) {
            Element input = span.parent().selectFirst("input[name], select[name], textarea[name]");
            Optional<Field> field = input == null ? Optional.empty() : field(input.attr("name"));
            if (field.isPresent()) {
                fieldErrors.add(new FieldError(field.get(), span.text()));
            } else {
                messages.add(span.text());
            }
        }
        // The one input Stripes flagged with class="error", for errors whose text names no label
        // ("The Passwords entered did not match." belongs to confirmPassword).
        List<Field> flagged = new ArrayList<>();
        page.doc().select("form input.error[name], form select.error[name], form textarea.error[name]")
                .forEach(e -> field(e.attr("name")).filter(f -> !flagged.contains(f)).ifPresent(flagged::add));
        for (Element li : page.doc().select("div:containsOwn(Please fix the following errors:) + ol > li")) {
            String message = li.text();
            Optional<Field> field = labels.entrySet().stream()
                    .filter(e -> java.util.regex.Pattern.compile("\\b" + java.util.regex.Pattern.quote(e.getKey()) + "\\b")
                            .matcher(message).find())
                    .max(Comparator.comparingInt(e -> e.getKey().length())).map(Map.Entry::getValue)
                    .or(() -> flagged.size() == 1 ? Optional.of(flagged.get(0)) : Optional.empty());
            if (field.isPresent()) {
                fieldErrors.add(new FieldError(field.get(), message));
            } else {
                messages.add(message);
            }
        }
        // Confirmations from Stripes' messages tag, in the layout.
        page.doc().select("ul.messages > li").forEach(li -> messages.add(li.text()));
        return new Outcome(screen, fieldErrors, messages, inputs(page), signedInAs(page), bugId(page, screen));
    }

    /** The fields the screen's forms ask for, in page order (visible inputs only, once each). */
    private static List<Field> inputs(Page page) {
        List<Field> inputs = new ArrayList<>();
        for (Element e : page.doc().select("form input[name], form select[name], form textarea[name]")) {
            String type = e.attr("type").toLowerCase(Locale.ROOT);
            if (type.equals("hidden") || type.equals("submit") || type.equals("checkbox")) {
                continue;
            }
            field(e.attr("name")).filter(f -> !inputs.contains(f)).ifPresent(inputs::add);
        }
        return inputs;
    }

    /** The header's "Welcome: Scooby Doo | Logout" → "Scooby Doo". */
    private static Optional<String> signedInAs(Page page) {
        return Optional.ofNullable(page.doc().selectFirst("#loginInfo")).map(Element::text)
                .map(t -> t.replaceFirst("^Welcome:\\s*", "").replaceFirst("\\s*\\|\\s*Logout$", "").strip())
                .filter(t -> !t.isEmpty());
    }

    private static Optional<Integer> bugId(Page page, Screen screen) {
        if (screen != Screen.BUG_FORM) {
            return Optional.empty();
        }
        return Optional.ofNullable(page.doc().selectFirst("form input[type=hidden][name=bug]"))
                .map(e -> e.attr("value")).filter(v -> v.matches("\\d+")).map(Integer::valueOf);
    }

    /** Label text → field, from the page's own {@code <label for=...>} elements. */
    private static Map<String, Field> labels(Page page) {
        Map<String, Field> labels = new LinkedHashMap<>();
        for (Element label : page.doc().select("label[for]")) {
            field(label.attr("for")).ifPresent(f -> labels.putIfAbsent(label.text().strip(), f));
        }
        return labels;
    }

    /** "bug.dueDate", "user.username", "people[3].email", "components[0].name" → the neutral field. */
    static Optional<Field> field(String htmlName) {
        String base = htmlName.replaceFirst("^(bug|user|people\\[\\d+\\]|components\\[\\d+\\])\\.", "");
        return Optional.ofNullable(FIELDS.get(base));
    }

    /** The legacy form's input name for a field ({@code bug.} prefix on the bug form). */
    static String bugFormName(Field field) {
        return FIELDS.entrySet().stream().filter(e -> e.getValue() == field).map(e -> "bug." + e.getKey())
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Not a bug form field: " + field));
    }

    /**
     * A date as the legacy pages print it: medium style in the server's locale (the page's
     * Content-Language, BUG-019), or {@code Date.toString()} when the request had no Accept-Language.
     */
    static LocalDate date(String text, Page page) {
        String t = text.strip();
        Locale locale = page.header("Content-Language").map(Locale::forLanguageTag).orElse(Locale.UK);
        try {
            return LocalDate.parse(t, DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale));
        } catch (DateTimeParseException e) {
            try {
                return ZonedDateTime.parse(t, DATE_TO_STRING).toLocalDate();
            } catch (DateTimeParseException e2) {
                throw new AssertionError("Unreadable date '" + t + "' (locale " + locale + ") on " + page);
            }
        }
    }
}
