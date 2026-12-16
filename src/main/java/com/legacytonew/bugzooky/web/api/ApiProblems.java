package com.legacytonew.bugzooky.web.api;

import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.core.JacksonException;
import org.springframework.web.context.request.WebRequest;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.beans.TypeMismatchException;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.HttpHeaders;
import java.util.List;
import java.time.LocalDate;
import com.legacytonew.bugzooky.bugs.domain.ConcurrentEditException;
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
    /** A body that breaks the rules (W6.S4): 400, with each field and why under {@code errors}. */
    @ExceptionHandler(InvalidInputException.class)
    ResponseEntity<ProblemDetail> invalid(InvalidInputException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "The request breaks " + e.errors().size() + " rule(s): see errors.");
        problem.setProperty("errors", e.errors());
        return ResponseEntity.badRequest().body(problem);
    }

    /**
     * A body that can't be read (W6.S10): a value that isn't its field's type names the field, as a broken rule
     * does, so a client can show it by the field; a body that isn't JSON at all says so.
     */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException e, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        Throwable cause = e.getCause();
        while (cause != null && !(cause instanceof JacksonException)) {
            cause = cause.getCause();
        }
        if (cause instanceof MismatchedInputException mismatch && !mismatch.getPath().isEmpty()) {
            String message = "can't be read as " + describe(mismatch.getTargetType())
                    + (mismatch instanceof InvalidFormatException invalid ? ": " + invalid.getValue() : "");
            return ResponseEntity.badRequest().headers(headers).body(invalid(new InvalidInputException(
                    List.of(new InvalidInputException.FieldError(path(mismatch), message)))).getBody());
        }
        if (cause instanceof StreamReadException) {
            return ResponseEntity.badRequest().headers(headers)
                    .body(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "The body isn't valid JSON."));
        }
        return super.handleHttpMessageNotReadable(e, headers, status, request);
    }

    /**
     * A parameter that can't be read (BUG-100): Spring's words, but a parameter sent more than once is named by
     * its values joined with commas, as Spring joins a repeated text parameter, not by a Java array's name.
     */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException e, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        if (e.getValue() instanceof Object[] values && e.getPropertyName() != null) {
            String shown = Arrays.stream(values).map(String::valueOf).collect(Collectors.joining(","));
            return ResponseEntity.status(status).headers(headers).body(ProblemDetail.forStatusAndDetail(status,
                    "Failed to convert '" + e.getPropertyName() + "' with value: '" + shown + "'"));
        }
        return super.handleTypeMismatch(e, headers, status, request);
    }

    /** The field as the API names it in errors: {@code bugs[1].componentId}. */
    static String path(JacksonException e) {
        StringBuilder path = new StringBuilder();
        for (JacksonException.Reference step : e.getPath()) {
            if (step.getPropertyName() != null) {
                path.append(path.isEmpty() ? "" : ".").append(step.getPropertyName());
            } else {
                path.append('[').append(step.getIndex()).append(']');
            }
        }
        return path.toString();
    }

    static String describe(Class<?> type) {
        if (type == null) {
            return "the type it should be";
        }
        if (type == LocalDate.class) {
            return "a date (yyyy-mm-dd)";
        }
        if (type == Integer.class || type == int.class || type == Long.class || type == long.class) {
            return "a whole number";
        }
        if (Number.class.isAssignableFrom(type) || type.isPrimitive() && type != boolean.class) {
            return "a number";
        }
        if (type == Boolean.class || type == boolean.class) {
            return "true or false";
        }
        if (CharSequence.class.isAssignableFrom(type)) {
            return "text";
        }
        if (java.util.Collection.class.isAssignableFrom(type) || type.isArray()) {
            return "a list";
        }
        return "an object";
    }

    /** A change from an older version than the stored one (W6.S4, DEV-036): 409, read it again. */
    @ExceptionHandler(ConcurrentEditException.class)
    ResponseEntity<ProblemDetail> conflict(ConcurrentEditException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Bug " + e.bugId() + " was changed by someone else since you read it: read it again and"
                        + " send its new version."));
    }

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
