package com.legacytonew.bugzooky.web.mvc.admin;

import java.text.MessageFormat;
import java.util.Locale;

import com.legacytonew.bugzooky.web.mvc.convert.LegacyIntegers;
import org.springframework.web.util.HtmlUtils;

/** What the admin page's two forms read alike: values as Stripes trimmed them, and the delete boxes' messages. */
final class AdminForms {

    private AdminForms() {
    }

    /** The value as Stripes bound it: trimmed with {@code String.trim}, and null when blank. */
    static String trimmed(String value) {
        String trimmed = value == null ? null : value.trim();
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }

    /** Stripes' message for a delete box that isn't a whole number, naming the value sent, escaped (DEV-016). */
    static String deleteIdMessage(String box, LegacyIntegers.Read read, Locale locale) {
        String value = HtmlUtils.htmlEscape(box);
        if (read instanceof LegacyIntegers.OutOfRange) {
            return new MessageFormat("The value ({0}) entered in field Delete Ids was out of the range {1} to {2}", locale)
                    .format(new Object[] {value, Integer.MIN_VALUE, Integer.MAX_VALUE});
        }
        return "The value (" + value + ") entered in field Delete Ids must be a valid number";
    }
}
