package com.legacytonew.bugzooky.web.api;

import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Errors from the API's controllers as RFC 9457 problems (W6.S1): Spring MVC's own exceptions (a bad
 * parameter, a body that doesn't parse, an unsupported type) become {@code ProblemDetail}s. Only the API's
 * controllers: the legacy pages keep their own error pages.
 */
@RestControllerAdvice(basePackageClasses = ApiPaths.class)
class ApiProblems extends ResponseEntityExceptionHandler {
}
