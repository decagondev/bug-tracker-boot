package com.legacytonew.bugzooky.web.security;

import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.people.domain.Person;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

/**
 * Keeps a login: the login page and registration check who someone is with the legacy rules and messages,
 * then call {@link #logIn}. The session gets a new id (BUG-047) and the CSRF token a new value, so neither
 * known before the login is any use after it.
 */
@Component
public class Logins {

    private final SecurityContextRepository contexts;
    private final ChangeSessionIdAuthenticationStrategy newSessionId = new ChangeSessionIdAuthenticationStrategy();
    private final CsrfAuthenticationStrategy newToken;

    public Logins(SecurityContextRepository contexts, CsrfTokenRepository tokens) {
        this.contexts = contexts;
        this.newToken = new CsrfAuthenticationStrategy(tokens);
    }

    public void logIn(Person person, HttpServletRequest request, HttpServletResponse response) {
        Authentication login = UsernamePasswordAuthenticationToken.authenticated(person, null,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
        request.getSession();
        newSessionId.onAuthentication(login, request, response);
        newToken.onAuthentication(login, request, response);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(login);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
    }

    /** The logged-in person, if there is one. */
    public static Optional<Person> current() {
        Authentication login = SecurityContextHolder.getContext().getAuthentication();
        return login != null && login.getPrincipal() instanceof Person person ? Optional.of(person) : Optional.empty();
    }
}
