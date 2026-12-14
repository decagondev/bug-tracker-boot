package com.legacytonew.bugzooky.web.spa;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Sends a browser that reads one of the pages' addresses ({@link AppRoutes}) to the app's screen for it
 * (W9.S2; every address since the pages were deleted in W9.S4). Only a read (GET or HEAD) is sent; nothing
 * answers a post to a page's address any more. The page's query is dropped: the app's screens take none of
 * the pages' parameters.
 * <p>
 * It runs before the login check, and on forwards too, so the entry address (which forwards to the login
 * address) leads to the app's login. (Not a {@code OncePerRequestFilter}: that one skips a forward inside
 * a request it has already seen.)
 */
final class AppRoutesFilter extends HttpFilter {

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean read = "GET".equals(request.getMethod()) || "HEAD".equals(request.getMethod());
        Optional<String> screen = read ? AppRoutes.appScreenFor(request.getServletPath()) : Optional.empty();
        if (screen.isPresent()) {
            response.sendRedirect(request.getContextPath() + screen.get());
        } else {
            chain.doFilter(request, response);
        }
    }

    /** Registers the filter, ahead of Spring Security's. */
    @Configuration
    static class Registration {

        @Bean
        FilterRegistrationBean<AppRoutesFilter> appRoutesFilter() {
            FilterRegistrationBean<AppRoutesFilter> registration = new FilterRegistrationBean<>(new AppRoutesFilter());
            registration.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.FORWARD);
            registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 80);
            return registration;
        }
    }
}
