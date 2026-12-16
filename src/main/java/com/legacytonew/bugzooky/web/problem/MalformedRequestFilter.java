package com.legacytonew.bugzooky.web.problem;

import java.io.IOException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Refuses a request whose parameters Tomcat can't decode, before anything reads them (DEV-010, RISK-005):
 * the API answers an RFC 9457 problem, 413 for an upload over the 2 MB limit (DEV-046) and 400 otherwise (W6.S6);
 * any other address answers the bare status. Tomcat throws as the parameters are read, which for a
 * multipart request reads the body; without this the upload's refusal would come back with no body.
 * (Until W9.S4 this also wrote the pages' refusal page.)
 */
public class MalformedRequestFilter extends OncePerRequestFilter {

    /** As {@code spring.servlet.multipart.max-request-size}, for the API's message. */
    static final String MAX_UPLOAD = "2 MB";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            request.getParameterNames(); // makes Tomcat parse now
        } catch (InvalidParameterException e) {
            boolean tooLarge = e.getErrorCode() == HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE;
            HttpStatus status = tooLarge ? HttpStatus.CONTENT_TOO_LARGE : HttpStatus.BAD_REQUEST;
            if (ApiProblemResponses.isApi(request)) {
                ApiProblemResponses.write(request, response, status,
                        tooLarge ? "The request is over the " + MAX_UPLOAD + " limit." : "The request's parameters can't be read.");
            } else {
                response.sendError(status.value());
            }
            return;
        }
        chain.doFilter(request, response);
    }

    /** After Spring's character-encoding filter, which must set UTF-8 before anything parses. */
    @Configuration
    static class Registration {

        @Bean
        FilterRegistrationBean<MalformedRequestFilter> malformedRequestFilter() {
            FilterRegistrationBean<MalformedRequestFilter> registration = new FilterRegistrationBean<>(new MalformedRequestFilter());
            registration.setName("MalformedRequestFilter");
            registration.addUrlPatterns("/*");
            registration.setDispatcherTypes(DispatcherType.REQUEST);
            registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 50);
            return registration;
        }
    }
}
