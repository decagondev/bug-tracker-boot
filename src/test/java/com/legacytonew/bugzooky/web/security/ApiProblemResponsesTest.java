package com.legacytonew.bugzooky.web.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** W6.S1: the hand-written problem JSON escapes what an address can carry. */
class ApiProblemResponsesTest {

    @Test
    void quotesBackslashesAndControlCharactersAreEscaped() {
        assertThat(ApiProblemResponses.json("/api/v1/\"x\"\\y\nz")).isEqualTo("/api/v1/\\\"x\\\"\\\\y\\u000az");
        assertThat(ApiProblemResponses.json("plain é")).isEqualTo("plain é");
    }
}
