package com.legacytonew.bugzooky.web.mvc;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * The Spring MVC twin of the legacy {@code SecurityInterceptor}, which went with the last Stripes page it
 * guarded, the source viewer (W3.S12), so this is the only login check (BHV-001): a request for one of the
 * application's handlers, without a logged-in user, is redirected to the login page with
 * {@code targetUrl} set to the path and query asked for. Handlers marked {@link PublicEndpoint} are
 * open. Handlers from outside the application, such as Spring Boot's error page, are left alone. That
 * matters: a legacy URL reaches Stripes only after Spring answers it with 404 (the strangler,
 * {@code DynamicMappingFilter}), and a login redirect on that error page would hide every legacy page.
 */
public class LoginRequiredInterceptor implements HandlerInterceptor {

    static final String LOGIN = "/bugzooky/Login.action";
    private static final String APPLICATION = "com.legacytonew.bugzooky.";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws java.io.IOException {
        if (!(handler instanceof HandlerMethod method) || !requiresLogin(method)
                || SessionUser.of(request).isPresent()) {
            return true;
        }
        String target = requestedPath(request) + (request.getQueryString() == null ? "" : "?" + request.getQueryString());
        String login = request.getContextPath() + LOGIN + "?targetUrl=" + URLEncoder.encode(target, StandardCharsets.UTF_8);
        request.getSession(); // as the original: the redirect starts a session, so it carries ;jsessionid
        // Stripes' filter declared the server's language on every response, redirects too (BHV-049); it
        // doesn't see addresses that don't end in .action, such as downloads (W3.S7).
        response.setLocale(RequestContextUtils.getLocale(request));
        response.sendRedirect(response.encodeRedirectURL(login));
        return false;
    }

    static boolean requiresLogin(HandlerMethod method) {
        return method.getBeanType().getName().startsWith(APPLICATION)
                && !AnnotatedElementUtils.hasAnnotation(method.getBeanType(), PublicEndpoint.class)
                && !method.hasMethodAnnotation(PublicEndpoint.class);
    }

    /** As Stripes' {@code HttpUtil.getRequestedPath}: the servlet path plus any path info. */
    private static String requestedPath(HttpServletRequest request) {
        return request.getServletPath() + (request.getPathInfo() == null ? "" : request.getPathInfo());
    }
}
