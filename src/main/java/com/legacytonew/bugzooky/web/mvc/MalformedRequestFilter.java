package com.legacytonew.bugzooky.web.mvc;

import java.io.IOException;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuses a request whose parameters Tomcat couldn't decode, with HTTP 400 (DEV-010, RISK-005).
 *
 * <p>Tomcat doesn't fail such a request: it drops the parameters after the bad one and flags it. The
 * legacy pages then saved a bug with those fields blanked. Asking for the parameters doesn't read a
 * multipart body (the app has no multipart config; Stripes parses uploads itself), so uploads are
 * untouched: {@code LegacyPagesUseTheServicesTest} saves one through this filter.
 */
public class MalformedRequestFilter extends OncePerRequestFilter {

    /** Tomcat's {@code Globals.PARAMETER_PARSE_FAILED_ATTR}. */
    static final String PARSE_FAILED = "org.apache.catalina.parameter_parse_failed";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        request.getParameterNames(); // makes Tomcat parse now
        if (request.getAttribute(PARSE_FAILED) != null) {
            BadRequestPage.write(response, BadRequestPage.UNREADABLE);
            return;
        }
        chain.doFilter(request, response);
    }
}
