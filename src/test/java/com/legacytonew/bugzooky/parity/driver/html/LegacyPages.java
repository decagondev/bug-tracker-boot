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
        String title = Optional.ofNullable(page.doc().selectFirst("title")).map(Element::text).orElse("");
        Screen screen = TITLES.get(title);
        if (screen == null) {
            throw new AssertionError("Unknown legacy page (title '" + title + "'): " + page);
        }
        return screen;
    }

    /** What the user sees: the screen, the field errors, and errors that name no field. */
    static Outcome outcome(Page page) {
        Screen screen = screen(page);
        if (screen == Screen.NOT_FOUND || screen == Screen.ERROR) {
            return Outcome.on(screen);
        }
        Map<String, Field> labels = labels(page);
        List<FieldError> fieldErrors = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        for (Element li : page.doc().select("div:containsOwn(Please fix the following errors:) + ol > li")) {
            String message = li.text();
            Optional<Field> field = labels.entrySet().stream().filter(e -> message.contains(e.getKey()))
                    .max(Comparator.comparingInt(e -> e.getKey().length())).map(Map.Entry::getValue);
            if (field.isPresent()) {
                fieldErrors.add(new FieldError(field.get(), message));
            } else {
                messages.add(message);
            }
        }
        return new Outcome(screen, fieldErrors, messages);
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
