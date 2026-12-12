package com.legacytonew.bugzooky.web.mvc;

import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import com.legacytonew.bugzooky.people.domain.Person;

/**
 * The logged-in person, kept in the session where the legacy pages kept it (the {@code user} attribute,
 * as {@code BugzookyActionBeanContext} did until W3.S13), so Stripes and Spring MVC pages shared one
 * login while both existed (PRD principle 3).
 */
public final class SessionUser {

    /** The session attribute both frameworks use. */
    public static final String ATTRIBUTE = "user";

    private SessionUser() {
    }

    /** The logged-in person, without creating a session. */
    public static Optional<Person> of(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return Optional.ofNullable(session == null ? null : (Person) session.getAttribute(ATTRIBUTE));
    }
}
