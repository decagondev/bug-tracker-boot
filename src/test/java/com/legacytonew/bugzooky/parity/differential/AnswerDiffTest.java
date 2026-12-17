package com.legacytonew.bugzooky.parity.differential;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** W17.S3: what the Java and Hono differential run counts as the same answer, and how it names a difference. */
class AnswerDiffTest {

    private static Answer json(String request, int status, String body) {
        return new Answer(request, status, "application/json", Map.of(), body.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void theSameAnswersHaveNoDifference() {
        List<Answer> answers = List.of(json("GET /api/v1/bugs/1", 200, "{\"id\":1,\"shortDescription\":\"x\"}"));

        assertThat(AnswerDiff.between(answers, answers)).isEmpty();
    }

    private static Answer csv(String body) {
        return new Answer("GET /api/v1/bugs/export", 200, "text/csv;charset=UTF-8", Map.of(),
                body.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void aTimeStampedJustNowInACsvFileDoesntCountButAnythingElseDoes() {
        String now = Instant.now().toString();
        String later = Instant.now().plusSeconds(3).toString();

        assertThat(AnswerDiff.between(List.of(csv("4,x," + now + "\r\n")), List.of(csv("4,x," + later + "\r\n"))))
                .isEmpty();
        assertThat(AnswerDiff.between(List.of(csv("4,x,2020-01-01T00:00:00Z\r\n")),
                List.of(csv("4,x,2020-01-02T00:00:00Z\r\n")))).hasSize(1);
        assertThat(AnswerDiff.between(List.of(csv("4,x\r\n")), List.of(csv("4,y\r\n")))).hasSize(1);
    }

    @Test
    void keyOrderAndATimeStampedJustNowDontCount() {
        String now = Instant.now().toString();
        String later = Instant.now().plusSeconds(3).toString();

        assertThat(AnswerDiff.between(
                List.of(json("POST /api/v1/bugs", 201, "{\"id\":5,\"openDate\":\"" + now + "\"}")),
                List.of(json("POST /api/v1/bugs", 201, "{\"openDate\":\"" + later + "\",\"id\":5}")))).isEmpty();
    }

    @Test
    void aTypeWrittenWithOrWithoutSpacesOrInAnotherCaseIsTheSame() {
        Answer java = new Answer("GET /api/v1/auth/me", 401, "application/problem+json;charset=UTF-8", Map.of(), new byte[0]);
        Answer hono = new Answer("GET /api/v1/auth/me", 401, "application/problem+json; charset=utf-8", Map.of(), new byte[0]);

        assertThat(AnswerDiff.between(List.of(java), List.of(hono))).isEmpty();
    }

    @Test
    void namesTheRequestAndWhatDiffers() {
        assertThat(AnswerDiff.between(
                List.of(json("PUT /api/v1/bugs/2", 200, "{\"version\":1}"),
                        new Answer("GET /api/v1/bugs/2/attachments/0", 200, "text/plain",
                                Map.of("Content-Disposition", "attachment;filename=\"a.txt\""), new byte[] {1, 2})),
                List.of(json("PUT /api/v1/bugs/2", 409, "{\"version\":0}"),
                        new Answer("GET /api/v1/bugs/2/attachments/0", 200, "text/plain",
                                Map.of("Content-Disposition", "attachment;filename=\"b.txt\""), new byte[] {1, 3}))))
                .containsExactly(
                        "#1 PUT /api/v1/bugs/2: status 200 on Java, 409 on Hono",
                        "#1 PUT /api/v1/bugs/2: body {\"version\":1} on Java, {\"version\":0} on Hono",
                        "#2 GET /api/v1/bugs/2/attachments/0: Content-Disposition attachment;filename=\"a.txt\" on Java, "
                                + "attachment;filename=\"b.txt\" on Hono",
                        "#2 GET /api/v1/bugs/2/attachments/0: body 2 bytes on Java, 2 other bytes on Hono");
    }

    @Test
    void aDifferentRequestOrCountIsNamedAndEndsTheComparison() {
        List<Answer> java = List.of(json("GET /api/v1/bugs", 200, "[]"), json("GET /api/v1/bugs/1", 200, "{}"));

        assertThat(AnswerDiff.between(java, List.of(json("GET /api/v1/bugs", 200, "[]"))))
                .containsExactly("Java answered 2 requests, Hono 1");
        assertThat(AnswerDiff.between(java, List.of(json("GET /api/v1/bugs", 200, "[]"), json("GET /api/v1/bugs/9", 200, "{}"))))
                .containsExactly("#2: GET /api/v1/bugs/1 on Java, GET /api/v1/bugs/9 on Hono");
    }
}
