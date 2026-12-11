package com.legacytonew.bugzooky.web.legacy;

import java.io.IOException;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

/**
 * The JSPs are views that the action beans forward to; asked for directly they don't exist (DEV-022,
 * BUG-033: they answered without a login, showing every user's email address). The one exception is
 * the entry page, {@code /bugzooky/index.jsp}, where {@code /} and {@code /bugzooky/} send the browser,
 * and the source viewer, whose addresses only end in ".jsp".
 * Mapped to {@code *.jsp} for direct requests only, so forwards and includes still reach them.
 */
public class JspViewsOnlyFilter extends OncePerRequestFilter {

    static final String ENTRY_PAGE = "/bugzooky/index.jsp";
    /** The source viewer's addresses end in ".jsp" when it shows one; it goes in W3.S12 (DEV-003). */
    static final String SOURCE_VIEWER = "/bugzooky/view/";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getServletPath();
        if (ENTRY_PAGE.equals(path) || path.startsWith(SOURCE_VIEWER)) {
            chain.doFilter(request, response);
        } else {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }
}
