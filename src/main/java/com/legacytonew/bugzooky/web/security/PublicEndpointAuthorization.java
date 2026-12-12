package com.legacytonew.bugzooky.web.security;

import java.util.function.Supplier;

import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.web.method.HandlerMethod;

/**
 * Who must log in (BHV-001): a request that one of the application's handlers answers needs a logged-in
 * user, unless the handler is public ({@link HandlerLookup#requiresLogin}). Anything else is let through to
 * answer for itself: Spring Boot's error page, the layout's files, and addresses nothing answers, which stay
 * "not found" rather than becoming a login, as before W4.S5.
 */
final class PublicEndpointAuthorization implements AuthorizationManager<RequestAuthorizationContext> {

    private final HandlerLookup handlers;

    PublicEndpointAuthorization(HandlerLookup handlers) {
        this.handlers = handlers;
    }

    @Override
    public AuthorizationDecision authorize(Supplier<? extends Authentication> authentication,
            RequestAuthorizationContext context) {
        HandlerMethod handler = handlers.find(context.getRequest());
        return new AuthorizationDecision(handler == null || !HandlerLookup.requiresLogin(handler)
                || handlers.loggedIn(authentication.get()));
    }
}
