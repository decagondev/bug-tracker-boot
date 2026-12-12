package com.legacytonew.bugzooky.web.mvc;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuses a request whose parameters Tomcat couldn't decode, with HTTP 400 (DEV-010, RISK-005).
 *
 * <p>Tomcat 10.1 didn't fail such a request: it dropped the parameters after the bad one and flagged it
 * (Tomcat 11, since W4.S8, throws as they are read, which this catches). The
 * legacy pages then saved a bug with those fields blanked. Since W4.S2 Spring reads uploads, so asking for
 * the parameters reads a multipart body here too; one over the 10 MB limit (Stripes' too) is refused with
 * that reason, where the original failed with a 500 and cut the connection.
 */
public class MalformedRequestFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            request.getParameterNames(); // makes Tomcat parse now
        } catch (InvalidParameterException e) {
            // Tomcat 11 (W4.S8) refuses here; Tomcat 10.1 dropped the parameters and flagged the request.
            boolean tooLarge = e.getErrorCode() == HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE;
            BadRequestPage.write(response, tooLarge ? BadRequestPage.TOO_LARGE : BadRequestPage.UNREADABLE);
            return;
        }
        chain.doFilter(request, response);
    }
}
