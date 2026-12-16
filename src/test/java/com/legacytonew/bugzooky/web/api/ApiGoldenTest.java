package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * W6.S10, ADR-017: the API's golden files. Each exchange is made on the seed data and its answer (status, the
 * headers a client acts on, and the body) is compared with the file kept for it in
 * {@code src/test/resources/api-golden} (not under {@code golden/}: these pin the API's own wording, not parity, so GR-04 doesn't guard them; GR-14 and review do). The parity scenarios hold the API to the legacy app's behaviour; these
 * hold it to its own: the words of every refusal, the shape of every answer. A change shows up as a difference
 * to review and commit: run {@code ./mvnw test -Dtest=ApiGoldenTest -Dgolden.update=true} to rewrite the files.
 * A time the API stamps (a new bug's open date) is written as {@code <now>}.
 */
class ApiGoldenTest extends BugzookyWebTest {

    /** W14.S2: these pin what every back end must answer, so they may run against any (ADR-021). */
    @Override
    protected boolean checksAnyBackEnd() {
        return true;
    }

    static final Path DIR = Path.of("src", "test", "resources", "api-golden");
    private static final String API = ApiPaths.BASE;
    private static final JsonMapper JSON = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
    private static final String LONG = "Long enough to be a description in bulk.";

    /** One request, made by someone logged in as scooby or by no one. */
    record Exchange(String name, boolean asScooby, String method, String path, String body) {

        @Override
        public String toString() {
            return name;
        }
    }

    static Stream<Exchange> exchanges() {
        return Stream.of(
                new Exchange("index", true, "GET", API, null),
                new Exchange("me-anonymous", false, "GET", API + "/auth/me", null),
                new Exchange("me", true, "GET", API + "/auth/me", null),
                new Exchange("login-wrong-password", false, "POST", API + "/auth/login",
                        "{\"username\": \"scooby\", \"password\": \"wrong\"}"),
                new Exchange("login-blank", false, "POST", API + "/auth/login", "{}"),
                new Exchange("register-blank", false, "POST", API + "/auth/register", "{}"),
                new Exchange("register-taken-and-mismatched", false, "POST", API + "/auth/register", """
                        {"username": "scooby", "firstName": "S", "lastName": "D", "password": "secret", "confirmPassword": "other"}"""),
                new Exchange("statuses", true, "GET", API + "/statuses", null),
                new Exchange("priorities", true, "GET", API + "/priorities", null),
                new Exchange("components", true, "GET", API + "/components", null),
                new Exchange("people", true, "GET", API + "/people", null),
                new Exchange("bugs", true, "GET", API + "/bugs", null),
                new Exchange("bugs-filtered-sorted", true, "GET", API + "/bugs?status=Assigned&sort=id,desc&size=2", null),
                new Exchange("bugs-bad-sort", true, "GET", API + "/bugs?sort=id,sideways", null),
                new Exchange("bugs-anonymous", false, "GET", API + "/bugs", null),
                new Exchange("bug", true, "GET", API + "/bugs/1", null),
                new Exchange("bug-unknown", true, "GET", API + "/bugs/999", null),
                new Exchange("bug-not-a-number", true, "GET", API + "/bugs/abc", null),
                new Exchange("bug-create", true, "POST", API + "/bugs", """
                        {"shortDescription": "Filed through the API", "longDescription": "Golden",
                         "componentId": 1, "ownerId": 2, "priority": "High", "status": "New",
                         "dueDate": "2026-12-31", "percentComplete": 0.5}"""),
                new Exchange("bug-create-refused", true, "POST", API + "/bugs", """
                        {"shortDescription": " ", "componentId": 99, "ownerId": 99, "priority": "Urgent",
                         "status": "Sleeping", "percentComplete": 1.5}"""),
                new Exchange("bug-create-unreadable", true, "POST", API + "/bugs", """
                        {"shortDescription": "Unreadable", "longDescription": "Date", "dueDate": "31/12/2026"}"""),
                new Exchange("bug-create-not-json", true, "POST", API + "/bugs", "{not json"),
                new Exchange("bug-update-stale", true, "PUT", API + "/bugs/1", """
                        {"version": 99, "shortDescription": "Stale", "longDescription": "Stale"}"""),
                new Exchange("bugs-batch-refused", true, "POST", API + "/bugs/batch", """
                        {"bugs": [{"shortDescription": "Too short below", "longDescription": "short"}, {}]}"""),
                new Exchange("components-batch", true, "POST", API + "/components/batch", """
                        {"save": [{"id": 1, "name": "Renamed"}, {"name": "Added"}], "delete": [4]}"""),
                new Exchange("components-batch-refused", true, "POST", API + "/components/batch", """
                        {"save": [{"id": 1, "name": "ab"}, {"id": 99, "name": "Ghost"}], "delete": [98]}"""),
                new Exchange("people-batch-refused", true, "POST", API + "/people/batch", """
                        {"save": [{"id": 1, "username": "SCOOBY", "firstName": "", "lastName": "R", "password": "secret"},
                                  {"username": "new", "firstName": "N", "lastName": "B", "email": "a..b@c.d"}]}"""),
                new Exchange("component-unknown", true, "GET", API + "/components/99", null),
                new Exchange("no-such-address", true, "GET", API + "/nothing-here", null),
                new Exchange("method-not-allowed", true, "DELETE", API + "/bugs", null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("exchanges")
    void theApiAnswersAsItsGoldenFileSays(Exchange exchange) {
        if (exchange.asScooby()) {
            Page login = web.json("POST", API + "/auth/login", "{\"username\": \"scooby\", \"password\": \"scooby\"}");
            assertThat(login.status()).as(login.body()).isEqualTo(200);
        }
        Page answer = exchange.body() == null && exchange.method().equals("GET") ? web.get(exchange.path())
                : web.json(exchange.method(), exchange.path(), exchange.body() == null ? "" : exchange.body());

        String recorded = JSON.writeValueAsString(record(exchange, answer)).replace("\r\n", "\n") + "\n";
        Path file = DIR.resolve(exchange.name() + ".json");
        if (Boolean.getBoolean("golden.update")) {
            write(file, recorded);
        }
        write(Path.of("target", "golden", "api", exchange.name() + ".json"), recorded);
        assertThat(Files.exists(file)).as("no golden file " + file + ": run with -Dgolden.update=true and review it").isTrue();
        assertThat(recorded).as("the answer differs from " + file + " (this run's is in target/golden/api)")
                .isEqualTo(read(file));
    }

    /** What a client acts on: the status, the type, where a new resource is or what is allowed, and the body. */
    static JsonNode record(Exchange exchange, Page answer) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("request", exchange.method() + " " + exchange.path() + (exchange.asScooby() ? " (as scooby)" : ""));
        node.put("status", answer.status());
        answer.header("Content-Type").ifPresent(type -> node.put("contentType", type));
        answer.header("Location").ifPresent(location -> node.put("location", location));
        answer.header("Allow").ifPresent(allow -> node.put("allow", allow));
        if (!answer.body().isEmpty()) {
            node.set("body", canonical(JSON.readTree(answer.body())));
        }
        return node;
    }

    /** Keys sorted, and a time stamped in the last minutes as {@code <now>}, so a run is the same every day. */
    static JsonNode canonical(JsonNode node) {
        if (node.isObject()) {
            Map<String, JsonNode> sorted = new TreeMap<>();
            node.properties().forEach(e -> sorted.put(e.getKey(), canonical(e.getValue())));
            ObjectNode copy = JsonNodeFactory.instance.objectNode();
            sorted.forEach(copy::set);
            return copy;
        }
        if (node.isArray()) {
            List<JsonNode> items = node.valueStream().map(ApiGoldenTest::canonical).toList();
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

    private static void write(Path file, String text) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
