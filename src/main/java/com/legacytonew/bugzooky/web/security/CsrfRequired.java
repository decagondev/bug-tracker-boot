package com.legacytonew.bugzooky.web.security;

import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.method.HandlerMethod;

/**
 * Which requests must carry the CSRF token (DEV-005): any but GET, HEAD, TRACE and OPTIONS that one of the
 * application's handlers answers, except one about to be sent to the login page. So the checks keep the
 * order they had before W4.S5: a method no handler takes is still 405, and an anonymous post to a page that
 * needs a login still goes to the login page; a token is asked for only where a page would act on the post.
 */
final class CsrfRequired implements RequestMatcher {

    private static final Set<String> SAFE = Set.of("GET", "HEAD", "TRACE", "OPTIONS");

    private final HandlerLookup handlers;
    private final String exempt;

    /** @param exempt a path posted without a page: the test profile's reset hook */
    CsrfRequired(HandlerLookup handlers, String exempt) {
        this.handlers = handlers;
        this.exempt = exempt;
    }

    @Override
    public boolean matches(HttpServletRequest request) {
        if (SAFE.contains(request.getMethod()) || exempt.equals(request.getServletPath())) {
            return false;
        }
        HandlerMethod handler = handlers.find(request);
        return handler != null && !(HandlerLookup.requiresLogin(handler)
                && !handlers.loggedIn(SecurityContextHolder.getContext().getAuthentication()));
    }
}
