package com.legacytonew.bugzooky.web.security;

import java.io.IOException;

import com.legacytonew.bugzooky.web.mvc.BadRequestPage;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;

/**
 * A post without the CSRF token its page carried, or with another session's, was not sent from a Bugzooky
 * page: it gets the page that says so (400), as a post without Stripes' {@code _sourcePage} does (DEV-010),
 * and changes nothing (DEV-005).
 */
final class NotFromAPageHandler implements AccessDeniedHandler {

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        if (e instanceof CsrfException) {
            BadRequestPage.write(response, BadRequestPage.NOT_FROM_A_PAGE);
        } else {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        }
    }
}
