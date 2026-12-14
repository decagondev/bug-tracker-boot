package com.legacytonew.bugzooky.web.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A Spring MVC handler anyone may use without logging in: the twin of the legacy {@code @Public} on an
 * ActionBean (BHV-001). On a controller class it covers every handler method; on a method, just that
 * one. Everything else in the application requires a login (Spring Security since W4.S5, whose
 * {@code PublicEndpointAuthorization} reads this annotation).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface PublicEndpoint {
}
