package com.legacytonew.bugzooky.web.api;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Errors from the API's controllers as RFC 9457 problems (W6.S1): Spring MVC's own exceptions (a bad
 * parameter, a body that doesn't parse, an unsupported type) become {@code ProblemDetail}s. Only the API's
 * controllers: the legacy pages keep their own error pages.
 */
@RestControllerAdvice(basePackageClasses = ApiPaths.class)
class ApiProblems extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiProblems.class);

    /**
     * Anything else a controller lets escape is a 500 problem (W6.S3), not Spring Boot's own error JSON;
     * the detail says nothing of the cause, which goes to the log.
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> unexpected(Exception e) throws Exception {
        if (e instanceof ErrorResponse || AnnotatedElementUtils.hasAnnotation(e.getClass(), ResponseStatus.class)) {
            throw e; // answered by the base class or by its own status
        }
        LOG.error("The API failed", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ProblemDetail
                .forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong on the server."));
    }
}
