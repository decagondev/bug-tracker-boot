package com.legacytonew.bugzooky.web.security;

import java.util.HashMap;
import java.util.Map;

import com.legacytonew.bugzooky.web.mvc.PublicEndpoint;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

/**
 * Which of the application's handlers Spring MVC will give a request, asked before it gets there, and
 * whether that handler needs a login: one unless it or its class is marked {@link PublicEndpoint}, as the
 * custom interceptor decided before W4.S5 (BHV-001).
 */
final class HandlerLookup {

    private static final String APPLICATION = "com.legacytonew.bugzooky.";

    private final ObjectProvider<RequestMappingHandlerMapping> handlers;
    private final AuthenticationTrustResolver trust = new AuthenticationTrustResolverImpl();

    HandlerLookup(ObjectProvider<RequestMappingHandlerMapping> handlers) {
        this.handlers = handlers;
    }

    /**
     * The handler Spring MVC will pick, or null if none (or none for this method). The lookup runs on a view
     * of the request whose attributes are its own, so it leaves nothing behind for the real dispatch.
     */
    HandlerMethod find(HttpServletRequest request) {
        HttpServletRequest probe = new OwnAttributes(request);
        ServletRequestPathUtils.parseAndCache(probe);
        try {
            HandlerExecutionChain chain = handlers.getObject().getHandler(probe);
            return chain != null && chain.getHandler() instanceof HandlerMethod method ? method : null;
        } catch (Exception noMatchForThisMethodOrType) {
            return null; // Spring MVC answers it itself: 405, 406, 415
        }
    }

    static boolean requiresLogin(HandlerMethod method) {
        return method.getBeanType().getName().startsWith(APPLICATION)
                && !AnnotatedElementUtils.hasAnnotation(method.getBeanType(), PublicEndpoint.class)
                && !method.hasMethodAnnotation(PublicEndpoint.class);
    }

    /** Whether someone has logged in (an anonymous visitor hasn't). */
    boolean loggedIn(Authentication who) {
        return who != null && who.isAuthenticated() && !trust.isAnonymous(who);
    }

    /** A request whose attributes set here stay here; reads fall back to the real request's. */
    private static final class OwnAttributes extends HttpServletRequestWrapper {

        private final Map<String, Object> own = new HashMap<>();

        OwnAttributes(HttpServletRequest request) {
            super(request);
        }

        @Override
        public Object getAttribute(String name) {
            return own.containsKey(name) ? own.get(name) : super.getAttribute(name);
        }

        @Override
        public void setAttribute(String name, Object value) {
            own.put(name, value);
        }

        @Override
        public void removeAttribute(String name) {
            own.put(name, null);
        }
    }
}
