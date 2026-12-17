package com.legacytonew.bugzooky.parity.differential;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.legacytonew.bugzooky.support.CanonicalJson;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Where two back ends' answers to the same requests differ (W17.S3): request by request, the status, the type
 * (its case and spacing aside), the headers a client acts on, and the body (JSON in its canonical form, so key
 * order and a time stamped just now don't count; a CSV file with such a time likewise, W20.S4; anything else
 * byte for byte).
 */
final class AnswerDiff {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private AnswerDiff() {
    }

    static List<String> between(List<Answer> java, List<Answer> hono) {
        List<String> differences = new ArrayList<>();
        for (int i = 0; i < Math.min(java.size(), hono.size()); i++) {
            Answer a = java.get(i);
            Answer b = hono.get(i);
            String at = "#" + (i + 1) + " " + a.request() + ": ";
            if (!a.request().equals(b.request())) {
                differences.add("#" + (i + 1) + ": " + a.request() + " on Java, " + b.request() + " on Hono");
                return differences;
            }
            if (a.status() != b.status()) {
                differences.add(at + "status " + a.status() + " on Java, " + b.status() + " on Hono");
            }
            if (!type(a.contentType()).equals(type(b.contentType()))) {
                differences.add(at + "type " + a.contentType() + " on Java, " + b.contentType() + " on Hono");
            }
            for (String name : Answer.COMPARED) {
                String x = a.headers().get(name);
                String y = b.headers().get(name);
                if (!Objects.equals(x, y)) {
                    differences.add(at + name + " " + Objects.requireNonNullElse(x, "(none)") + " on Java, "
                            + Objects.requireNonNullElse(y, "(none)") + " on Hono");
                }
            }
            body(a, b).ifPresent(d -> differences.add(at + "body " + d));
        }
        if (java.size() != hono.size()) {
            differences.add("Java answered " + java.size() + " requests, Hono " + hono.size());
        }
        return differences;
    }

    private static String type(String contentType) {
        return contentType.replace(" ", "").toLowerCase(Locale.ROOT);
    }

    private static Optional<String> body(Answer a, Answer b) {
        Optional<JsonNode> x = json(a);
        Optional<JsonNode> y = json(b);
        if (x.isPresent() && y.isPresent()) {
            return x.get().equals(y.get()) ? Optional.empty()
                    : Optional.of(JSON.writeValueAsString(x.get()) + " on Java, " + JSON.writeValueAsString(y.get()) + " on Hono");
        }
        if (Arrays.equals(a.body(), b.body())) {
            return Optional.empty();
        }
        if (type(a.contentType()).startsWith("text/csv") && type(b.contentType()).startsWith("text/csv")
                && csv(a).equals(csv(b))) {
            return Optional.empty();
        }
        return Optional.of(a.body().length + " bytes on Java, " + b.body().length
                + (a.body().length == b.body().length ? " other" : "") + " bytes on Hono");
    }

    private static final java.util.regex.Pattern INSTANT =
            java.util.regex.Pattern.compile("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z");

    /** A CSV file (W20.S4) with each time stamped in the last minutes written as {@code <now>}, as JSON's are. */
    private static String csv(Answer answer) {
        return INSTANT.matcher(new String(answer.body(), StandardCharsets.UTF_8)).replaceAll(m -> {
            java.time.Instant at = java.time.Instant.parse(m.group());
            return java.time.Duration.between(at, java.time.Instant.now()).abs()
                    .compareTo(java.time.Duration.ofMinutes(10)) < 0 ? "<now>" : m.group();
        });
    }

    private static Optional<JsonNode> json(Answer answer) {
        if (!answer.contentType().toLowerCase(Locale.ROOT).contains("json") || answer.body().length == 0) {
            return Optional.empty();
        }
        try {
            return Optional.of(CanonicalJson.of(JSON.readTree(new String(answer.body(), StandardCharsets.UTF_8))));
        } catch (JacksonException e) {
            return Optional.empty();
        }
    }
}
