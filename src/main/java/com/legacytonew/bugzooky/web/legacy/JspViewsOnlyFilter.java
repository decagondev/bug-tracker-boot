package com.legacytonew.bugzooky.web.legacy;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

/**
 * The JSPs are views that the action beans forward to; asked for directly they don't exist (DEV-022,
 * BUG-033: they answered without a login, showing every user's email address). The one exception is
 * the entry page, {@code /bugzooky/index.jsp}, where {@code /} and {@code /bugzooky/} send the browser:
 * its JSP only forwarded to the login page, and this filter sends the browser to the app's login screen
 * (ADR-005, W9.S5), so no JSP is left.
 * (The source viewer's addresses, which also ended in ".jsp", went with it in W3.S12, DEV-003.)
 * Mapped to {@code *.jsp} for direct requests only, so forwards and includes still reach them.
 */
public class JspViewsOnlyFilter extends OncePerRequestFilter {

    static final String ENTRY_PAGE = "/bugzooky/index.jsp";
    static final String LOGIN = "/app/login";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getServletPath();
        if (ENTRY_PAGE.equals(path)) {
            response.sendRedirect(request.getContextPath() + LOGIN);
        } else {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }
}
