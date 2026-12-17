package com.legacytonew.bugzooky.bugs.domain;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The {@code @username} mentions in a comment (W22.S3, ADR-024): an {@code @} not after a letter, digit, {@code _}
 * or another {@code @}, then letters, digits, {@code _}, {@code .} and {@code -}, less any {@code .} or {@code -} at
 * the end, as a sentence's full stop. Names are lower case, as usernames are matched ignoring case.
 */
public final class Mentions {

    private static final Pattern MENTION = Pattern.compile("(?<![A-Za-z0-9_@])@([A-Za-z0-9_.-]+)");

    private Mentions() {
    }

    /** The names mentioned in the text, lower case, each once, in the order first mentioned. */
    public static Set<String> in(String text) {
        Set<String> names = new LinkedHashSet<>();
        Matcher m = MENTION.matcher(text == null ? "" : text);
        while (m.find()) {
            String name = m.group(1).replaceFirst("[.-]+$", "");
            if (!name.isEmpty()) {
                names.add(name.toLowerCase(Locale.ROOT));
            }
        }
        return names;
    }

    /** The names the new text mentions that the old didn't (an edit's new mentions). */
    public static Set<String> added(String before, String after) {
        Set<String> names = in(after);
        names.removeAll(in(before));
        return names;
    }
}
