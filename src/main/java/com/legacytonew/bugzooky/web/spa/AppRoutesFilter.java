package com.legacytonew.bugzooky.web.spa;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Sends a browser that reads a page whose route has moved ({@link AppRoutes}) to the app's screen for it
 * (W9.S2). Only a read (GET or HEAD) is sent: a form still posted to a page is still taken, so a page open
 * in a browser when the switch is made keeps working. The answer is a 302, not a 301: the switch can be
 * undone, and a browser would remember a 301. The page's query is dropped; the app's screens take none of
 * the pages' parameters.
 * <p>
 * It runs before the login check, so a visitor not logged in gets the app's login, not the pages', and on
 * forwards too, so the entry address (which forwards to the login page) follows the login route. (Not a
 * {@code OncePerRequestFilter}: that one skips a forward inside a request it has already seen.)
 */
final class AppRoutesFilter extends HttpFilter {

    private final AppRoutes routes;

    AppRoutesFilter(AppRoutes routes) {
        this.routes = routes;
    }

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean read = "GET".equals(request.getMethod()) || "HEAD".equals(request.getMethod());
        Optional<String> screen = read ? routes.appScreenFor(request.getServletPath()) : Optional.empty();
        if (screen.isPresent()) {
            response.sendRedirect(request.getContextPath() + screen.get());
        } else {
            chain.doFilter(request, response);
        }
    }

    /** Registers the filter, ahead of Spring Security's; while no route has moved it passes everything on. */
    @Configuration
    static class Registration {

        @Bean
        FilterRegistrationBean<AppRoutesFilter> appRoutesFilter(@Value("${bugzooky.ui.app-routes:}") String property) {
            AppRoutes routes = AppRoutes.of(property);
            FilterRegistrationBean<AppRoutesFilter> registration = new FilterRegistrationBean<>(new AppRoutesFilter(routes));
            registration.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.FORWARD);
            registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 80);
            return registration;
        }
    }
}
