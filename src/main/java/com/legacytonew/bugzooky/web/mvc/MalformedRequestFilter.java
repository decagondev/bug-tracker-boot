package com.legacytonew.bugzooky.web.mvc;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuses a request whose parameters Tomcat couldn't decode, with HTTP 400 (DEV-010, RISK-005).
 *
 * <p>Tomcat doesn't fail such a request: it drops the parameters after the bad one and flags it. The
 * legacy pages then saved a bug with those fields blanked. Since W4.S2 Spring reads uploads, so asking for
 * the parameters reads a multipart body here too; one over the 10 MB limit (Stripes' too) is refused with
 * that reason, where the original failed with a 500 and cut the connection.
 */
public class MalformedRequestFilter extends OncePerRequestFilter {

    /** Tomcat's {@code Globals.PARAMETER_PARSE_FAILED_ATTR}. */
    static final String PARSE_FAILED = "org.apache.catalina.parameter_parse_failed";
    /** Tomcat's {@code Globals.PARAMETER_PARSE_FAILED_REASON_ATTR}, a {@code Parameters.FailReason}. */
    static final String PARSE_FAILED_REASON = "org.apache.catalina.parameter_parse_failed_reason";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        request.getParameterNames(); // makes Tomcat parse now
        if (request.getAttribute(PARSE_FAILED) != null) {
            boolean tooLarge = "POST_TOO_LARGE".equals(String.valueOf(request.getAttribute(PARSE_FAILED_REASON)));
            BadRequestPage.write(response, tooLarge ? BadRequestPage.TOO_LARGE : BadRequestPage.UNREADABLE);
            return;
        }
        chain.doFilter(request, response);
    }
}
