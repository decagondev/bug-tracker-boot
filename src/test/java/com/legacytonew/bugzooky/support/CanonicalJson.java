package com.legacytonew.bugzooky.support;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * An API answer's body in a form two runs can compare (the golden files, W6.S9; the Java and Hono differential
 * run, W17.S3): keys sorted, and a time stamped in the last minutes written as {@code <now>}.
 */
public final class CanonicalJson {

    private CanonicalJson() {
    }

    public static JsonNode of(JsonNode node) {
        if (node.isObject()) {
            Map<String, JsonNode> sorted = new TreeMap<>();
            node.properties().forEach(e -> sorted.put(e.getKey(), of(e.getValue())));
            ObjectNode copy = JsonNodeFactory.instance.objectNode();
            sorted.forEach(copy::set);
            return copy;
        }
        if (node.isArray()) {
            List<JsonNode> items = node.valueStream().map(CanonicalJson::of).toList();
            return JsonNodeFactory.instance.arrayNode().addAll(items);
        }
        if (node.isString() && isNow(node.asString())) {
            return JsonNodeFactory.instance.stringNode("<now>");
        }
        return node;
    }

    static boolean isNow(String text) {
        try {
            return Duration.between(Instant.parse(text), Instant.now()).abs().compareTo(Duration.ofMinutes(10)) < 0;
        } catch (DateTimeParseException e) {
            return false;
        }
    }
}
