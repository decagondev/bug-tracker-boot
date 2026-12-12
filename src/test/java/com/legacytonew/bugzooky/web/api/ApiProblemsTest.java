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
}
