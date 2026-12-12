package com.legacytonew.bugzooky.web.security;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import com.legacytonew.bugzooky.web.mvc.login.LoginController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.servlet.LocaleResolver;

/**
 * Sends a request that needs a login to the login page, as the original did (BHV-001): with {@code targetUrl}
 * set to the path and query asked for, so the login can return there.
 */
final class LoginPageEntryPoint implements AuthenticationEntryPoint {

    private final LocaleResolver locales;

    LoginPageEntryPoint(LocaleResolver locales) {
        this.locales = locales;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        String target = requestedPath(request) + (request.getQueryString() == null ? "" : "?" + request.getQueryString());
        String login = request.getContextPath() + LoginController.LOGIN + "?targetUrl="
                + URLEncoder.encode(target, StandardCharsets.UTF_8);
        request.getSession(); // as the original: the redirect starts a session, so it carries ;jsessionid
        // The server's language on every response, redirects too (BHV-049), downloads included, which
        // LegacyLanguageFilter doesn't see; this runs before Spring MVC, so it asks the resolver itself.
        response.setLocale(locales.resolveLocale(request));
        response.sendRedirect(response.encodeRedirectURL(login));
    }

    /** As Stripes' {@code HttpUtil.getRequestedPath}: the servlet path plus any path info. */
    private static String requestedPath(HttpServletRequest request) {
        return request.getServletPath() + (request.getPathInfo() == null ? "" : request.getPathInfo());
    }
}
