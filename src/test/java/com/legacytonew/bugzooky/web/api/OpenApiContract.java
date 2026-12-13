package com.legacytonew.bugzooky.web.api;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The API's OpenAPI contract, read so that a real answer can be held to it (W6.S9): the operation is in the
 * contract, its status is one the operation documents, its content type is one documented for that status,
 * and a JSON body fits the schema. The schema check covers what this contract uses: {@code $ref},
 * {@code anyOf}, {@code type} (one or several, {@code "null"} too), {@code required}, {@code properties},
 * {@code additionalProperties}, {@code items}, {@code enum} and the {@code date}, {@code date-time} and
 * {@code int32} formats. Stricter than JSON Schema in one way, on purpose: a field the schema doesn't name
 * is wrong unless it allows {@code additionalProperties}, so an answer can't grow fields the contract hides.
 */
final class OpenApiContract {

    /** One documented answer: an operation (method and path template) and a status it can give. */
    record Answer(String method, String path, String status) {
        @Override
        public String toString() {
            return method + " " + path + " " + status;
        }
    }

    private record Route(String method, String template, Pattern pattern, JsonNode operation) {
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Set<String> METHODS = Set.of("get", "put", "post", "delete", "patch");

    private final JsonNode root;
    private final List<Route> routes = new ArrayList<>();

    private OpenApiContract(JsonNode root) {
        this.root = root;
        for (Map.Entry<String, JsonNode> path : root.get("paths").properties()) {
            Pattern pattern = Pattern.compile(path.getKey().replaceAll("\\{[^/]+}", "[^/]+"));
            for (Map.Entry<String, JsonNode> operation : path.getValue().properties()) {
                if (METHODS.contains(operation.getKey())) {
                    routes.add(new Route(operation.getKey().toUpperCase(Locale.ROOT), path.getKey(), pattern,
                            operation.getValue()));
                }
            }
        }
        // A literal segment wins over a variable one: /bugs/batch before /bugs/{id}.
        routes.sort(Comparator.comparingLong(r -> r.template().chars().filter(c -> c == '{').count()));
    }

    static OpenApiContract parse(String json) {
        return new OpenApiContract(JSON.readTree(json));
    }

    /** Every answer the contract documents, each operation with each of its statuses. */
    Set<Answer> documented() {
        Set<Answer> all = new LinkedHashSet<>();
        for (Route route : routes) {
            for (String status : route.operation().get("responses").propertyNames()) {
                all.add(new Answer(route.method(), route.template(), status));
            }
        }
        return all;
    }

    /**
     * Holds one answer to the contract and names it, or throws an {@link AssertionError} listing every way
     * it differs.
     *
     * @param path the request's path below the context root, without its query, such as {@code /api/v1/bugs/2}
     */
    Answer check(String method, String path, int status, String contentType, String body) {
        Route route = routes.stream().filter(r -> r.method().equals(method) && r.pattern().matcher(path).matches())
                .findFirst().orElseThrow(() -> new AssertionError(method + " " + path + " isn't in the contract"));
        String where = method + " " + route.template() + " answered " + status;
        JsonNode response = route.operation().get("responses").get(String.valueOf(status));
        if (response == null) {
            throw new AssertionError(where + ", which the contract doesn't document; it documents "
                    + route.operation().get("responses").propertyNames());
        }
        List<String> errors = new ArrayList<>();
        JsonNode content = response.get("content");
        boolean hasBody = body != null && !body.isEmpty();
        if (content == null || content.isEmpty()) {
            if (hasBody) {
                errors.add("a body, but the contract documents none");
            }
        } else if (!hasBody) {
            errors.add("no body, but the contract documents " + content.propertyNames());
        } else {
            String type = contentType == null ? "" : contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
            String documented = content.propertyNames().stream().filter(d -> mediaTypeMatches(d, type)).findFirst()
                    .orElse(null);
            if (documented == null) {
                errors.add("content type " + type + ", but the contract documents " + content.propertyNames());
            } else if (type.endsWith("json")) {
                JsonNode value;
                try {
                    value = JSON.readTree(body);
                } catch (JacksonException e) {
                    throw new AssertionError(where + " with a body that isn't JSON: " + body, e);
                }
                validate(value, content.get(documented).get("schema"), "$", errors);
            }
        }
        if (!errors.isEmpty()) {
            throw new AssertionError(where + ", which differs from the contract:\n  " + String.join("\n  ", errors)
                    + "\nbody: " + body);
        }
        return new Answer(method, route.template(), String.valueOf(status));
    }

    private static boolean mediaTypeMatches(String documented, String actual) {
        if (documented.equals("*/*") || documented.equals(actual)) {
            return true;
        }
        return documented.endsWith("/*") && actual.startsWith(documented.substring(0, documented.length() - 1));
    }

    /** The schema itself, or the one its {@code $ref} names. */
    private JsonNode resolve(JsonNode schema) {
        JsonNode at = schema;
        while (at.has("$ref")) {
            String ref = at.get("$ref").asString();
            if (!ref.startsWith("#/")) {
                throw new IllegalStateException("only local references are read: " + ref);
            }
            JsonNode target = root;
            for (String part : ref.substring(2).split("/")) {
                target = target.get(part);
                if (target == null) {
                    throw new AssertionError("the contract refers to " + ref + ", which it doesn't hold");
                }
            }
            at = target;
        }
        return at;
    }

    void validate(JsonNode value, JsonNode schemaOrRef, String at, List<String> errors) {
        if (schemaOrRef == null) {
            return;
        }
        JsonNode schema = resolve(schemaOrRef);
        if (schema.has("anyOf")) {
            for (JsonNode branch : schema.get("anyOf").values()) {
                List<String> branchErrors = new ArrayList<>();
                validate(value, branch, at, branchErrors);
                if (branchErrors.isEmpty()) {
                    return;
                }
            }
            errors.add(at + " fits none of the contract's choices (" + value + ")");
            return;
        }
        Set<String> types = types(schema);
        if (!types.isEmpty() && types.stream().noneMatch(t -> isOfType(value, t))) {
            errors.add(at + " is " + describe(value) + ", but the contract says " + String.join(" or ", types));
            return;
        }
        if (value.isNull()) {
            return;
        }
        if (schema.has("enum") && schema.get("enum").values().stream().noneMatch(e -> e.equals(value))) {
            errors.add(at + " is " + value + ", which isn't one of " + schema.get("enum"));
        }
        if (schema.has("format")) {
            checkFormat(value, schema.get("format").asString(), at, errors);
        }
        if (value.isObject()) {
            validateObject(value, schema, at, errors);
        } else if (value.isArray() && schema.has("items")) {
            int index = 0;
            for (JsonNode item : value.values()) {
                validate(item, schema.get("items"), at + "[" + index++ + "]", errors);
            }
        }
    }

    private void validateObject(JsonNode value, JsonNode schema, String at, List<String> errors) {
        if (schema.has("required")) {
            for (JsonNode name : schema.get("required").values()) {
                if (!value.has(name.asString())) {
                    errors.add(at + "." + name.asString() + " is missing, but the contract requires it");
                }
            }
        }
        JsonNode properties = schema.get("properties");
        JsonNode additional = schema.get("additionalProperties");
        for (Map.Entry<String, JsonNode> field : value.properties()) {
            String fieldAt = at + "." + field.getKey();
            if (properties != null && properties.has(field.getKey())) {
                validate(field.getValue(), properties.get(field.getKey()), fieldAt, errors);
            } else if (additional != null && additional.isObject()) {
                validate(field.getValue(), additional, fieldAt, errors);
            } else if (additional == null || !additional.asBoolean()) {
                errors.add(fieldAt + " is in the answer, but not in the contract");
            }
        }
    }

    private static Set<String> types(JsonNode schema) {
        Set<String> types = new LinkedHashSet<>();
        JsonNode type = schema.get("type");
        if (type == null) {
            return types;
        }
        if (type.isArray()) {
            type.values().forEach(t -> types.add(t.asString()));
        } else {
            types.add(type.asString());
        }
        return types;
    }

    private static boolean isOfType(JsonNode value, String type) {
        return switch (type) {
            case "null" -> value.isNull();
            case "string" -> value.isString();
            case "integer" -> value.isIntegralNumber();
            case "number" -> value.isNumber();
            case "boolean" -> value.isBoolean();
            case "array" -> value.isArray();
            case "object" -> value.isObject();
            default -> throw new IllegalStateException("a type the contract checker doesn't know: " + type);
        };
    }

    private static String describe(JsonNode value) {
        if (value.isNull()) {
            return "null";
        }
        return value.getNodeType().name().toLowerCase(Locale.ROOT) + " " + value;
    }

    private static void checkFormat(JsonNode value, String format, String at, List<String> errors) {
        try {
            switch (format) {
                case "date" -> LocalDate.parse(value.asString());
                case "date-time" -> OffsetDateTime.parse(value.asString());
                case "int32" -> {
                    if (!value.canConvertToInt()) {
                        errors.add(at + " is " + value + ", beyond the contract's int32");
                    }
                }
                default -> {
                    // int64, float, uri-reference, binary: the type check is enough
                }
            }
        } catch (DateTimeParseException e) {
            errors.add(at + " is " + value + ", not a " + format + " as the contract says");
        }
    }
}
