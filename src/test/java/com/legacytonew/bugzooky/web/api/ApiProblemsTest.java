package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.Test;

/** W6.S3: an exception no other handler answers is a 500 problem that keeps its cause to the log. */
class ApiProblemsTest {

    private final ApiProblems problems = new ApiProblems();

    @Test
    void anUnexpectedExceptionIsA500ProblemWithoutItsMessage() throws Exception {
        ResponseEntity<ProblemDetail> answer = problems.unexpected(new IllegalStateException("db password is x"));

        assertThat(answer.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(answer.getBody().getStatus()).isEqualTo(500);
        assertThat(answer.getBody().getDetail()).isEqualTo("Something went wrong on the server.");
    }

    @ResponseStatus(HttpStatus.CONFLICT)
    static class Annotated extends RuntimeException {
    }

    @Test
    void exceptionsThatCarryTheirOwnStatusAreLeftToIt() {
        ResponseStatusException withStatus = new ResponseStatusException(HttpStatus.NOT_FOUND);
        assertThatThrownBy(() -> problems.unexpected(withStatus)).isSameAs(withStatus);
        Annotated annotated = new Annotated();
        assertThatThrownBy(() -> problems.unexpected(annotated)).isSameAs(annotated);
    }

    /** W6.S10: how an unreadable value's field and type are named. */
    @Test
    void anUnreadableValueIsDescribedByItsType() {
        assertThat(java.util.stream.Stream.of(java.time.LocalDate.class, Integer.class, int.class, Long.class, long.class,
                java.math.BigDecimal.class, Float.class, double.class, Boolean.class, boolean.class, String.class,
                java.util.List.class, int[].class, Object.class).map(ApiProblems::describe))
                .containsExactly("a date (yyyy-mm-dd)", "a whole number", "a whole number", "a whole number", "a whole number",
                        "a number", "a number", "a number", "true or false", "true or false", "text", "a list", "a list", "an object");
        assertThat(ApiProblems.describe(null)).isEqualTo("the type it should be");
        tools.jackson.databind.json.JsonMapper json = tools.jackson.databind.json.JsonMapper.builder().build();
        tools.jackson.core.JacksonException e = org.assertj.core.api.Assertions.catchThrowableOfType(
                tools.jackson.core.JacksonException.class,
                () -> json.readValue("{\"bugs\": [{}, {\"id\": \"x\"}]}", BugBatchInput.class));
        assertThat(ApiProblems.path(e)).isEqualTo("bugs[1].id");
    }

    /** W6.S10: a converter that wraps Jackson's exception in its own still gets the field named. */
    @Test
    void anUnreadableValueWrappedInAnotherExceptionStillNamesItsField() {
        tools.jackson.databind.json.JsonMapper json = tools.jackson.databind.json.JsonMapper.builder().build();
        tools.jackson.core.JacksonException jackson = org.assertj.core.api.Assertions.catchThrowableOfType(
                tools.jackson.core.JacksonException.class,
                () -> json.readValue("{\"bugs\": [{\"id\": \"x\"}]}", BugBatchInput.class));
        org.springframework.http.converter.HttpMessageNotReadableException e =
                new org.springframework.http.converter.HttpMessageNotReadableException("unreadable",
                        new IllegalStateException("wrapped", jackson),
                        new org.springframework.mock.http.MockHttpInputMessage(new byte[0]));

        ResponseEntity<Object> answer = problems.handleHttpMessageNotReadable(e, new org.springframework.http.HttpHeaders(),
                HttpStatus.BAD_REQUEST, new org.springframework.web.context.request.ServletWebRequest(
                        new org.springframework.mock.web.MockHttpServletRequest()));

        assertThat(answer.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(((ProblemDetail) answer.getBody()).getProperties().get("errors").toString()).contains("bugs[0].id");
    }
}
