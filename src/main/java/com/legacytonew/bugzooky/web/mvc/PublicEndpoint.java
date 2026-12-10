package com.legacytonew.bugzooky.web.mvc;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A Spring MVC handler anyone may use without logging in: the twin of the legacy {@code @Public} on an
 * ActionBean (BHV-001). On a controller class it covers every handler method; on a method, just that
 * one. Everything else in the application requires the {@code user} session attribute
 * ({@link LoginRequiredInterceptor}).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface PublicEndpoint {
}
