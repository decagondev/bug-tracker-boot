package com.legacytonew.bugzooky.web.mvc.convert;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.legacytonew.bugzooky.people.domain.Person;

/**
 * A person's name the ways the legacy {@code PersonFormatter} wrote it, for templates
 * ({@code ${@personNames.full(person, '%F %L')}}): "full" fills a pattern where %F is the first name, %L
 * the last, %U the username and %E the email ({@code "%L, %F (%U)"} by default); "short" is the username.
 * Missing parts are empty, and so is a missing person.
 */
@Component("personNames")
public class PersonNames {

    static final String DEFAULT_PATTERN = "%L, %F (%U)";
    private static final Pattern PART = Pattern.compile("%[EFLU]");

    public String full(Person person, String pattern) {
        if (person == null) {
            return "";
        }
        Matcher m = PART.matcher(pattern == null ? DEFAULT_PATTERN : pattern);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String part = switch (m.group().charAt(1)) {
                case 'E' -> person.getEmail();
                case 'F' -> person.getFirstName();
                case 'L' -> person.getLastName();
                default -> person.getUsername();
            };
            m.appendReplacement(out, Matcher.quoteReplacement(part == null ? "" : part));
        }
        return m.appendTail(out).toString();
    }

    public String shortName(Person person) {
        return person == null || person.getUsername() == null ? "" : person.getUsername();
    }
}
