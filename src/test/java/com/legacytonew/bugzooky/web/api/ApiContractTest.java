package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W6.S9: the API's contract tests, with REST Assured. Every answer a test here gets is held to the OpenAPI
 * contract ({@link ApiSession}): a status, content type or field the contract doesn't describe fails the
 * test. And every answer the contract documents must be one a test here gets, so the contract can't promise
 * what the API doesn't do, and a new endpoint or refusal needs an example here before the build passes.
 */
class ApiContractTest extends BugzookyWebTest {

    /** W14.S2: these pin what every back end must answer, so they may run against any (ADR-021). */
    @Override
    protected boolean checksAnyBackEnd() {
        return true;
    }

    private static final String API = ApiPaths.BASE;
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int NOBODY = 999_999;
    private static final String LONG = "Steps: open it, then watch it fail.";

    private final Set<OpenApiContract.Answer> seen = ConcurrentHashMap.newKeySet();
    private OpenApiContract contract;
    private String contractJson;
    private String base;

    @BeforeEach
    void readTheContract() {
        String root = web.resolve("").toString();
        base = root.endsWith("/") ? root.substring(0, root.length() - 1) : root;
        contractJson = web.get(ApiPaths.OPENAPI).body();
        contract = OpenApiContract.parse(contractJson);
    }

    private ApiSession anonymous() {
        return new ApiSession(base, contract, seen);
    }

    private ApiSession scooby() {
        return anonymous().logIn("scooby", "scooby");
    }

    private static Map<String, Object> bug(Integer version) {
        Map<String, Object> bug = new java.util.LinkedHashMap<>(Map.of("shortDescription", "Printer on fire",
                "longDescription", LONG, "status", "Assigned", "priority", "Critical", "componentId", 1,
                "ownerId", 2, "dueDate", "2027-01-31", "percentComplete", 0.4));
        if (version != null) {
            bug.put("version", version);
        }
        return bug;
    }

    private static Map<String, Object> batch(int id, int version) {
        return Map.of("bugs", List.of(Map.of("id", id, "version", version, "componentId", 1, "ownerId", 2,
                "priority", "High", "shortDescription", "Saved in a batch", "longDescription", LONG)));
    }

    private static Map<String, Object> person(boolean withPassword) {
        Map<String, Object> person = new java.util.LinkedHashMap<>(Map.of("username", "contract",
                "firstName", "Con", "lastName", "Tract", "email", "contract@example.com"));
        if (withPassword) {
            person.put("password", "secret1");
        }
        return person;
    }

    private static final Map<String, Object> REGISTRATION = Map.of("username", "newbie", "firstName", "New",
            "lastName", "Person", "password", "secret", "confirmPassword", "secret");

    /** A body that passes every rule of the operation, so only what the test changes can refuse it. */
    private static Object goodBody(String method, String template) {
        return switch (method + " " + template) {
            case "POST /api/v1/components", "PUT /api/v1/components/{id}" -> Map.of("name", "Contract");
            case "POST /api/v1/people" -> person(true);
            case "PUT /api/v1/people/{id}" -> person(false);
            case "POST /api/v1/bugs" -> bug(null);
            case "PUT /api/v1/bugs/{id}" -> bug(0);
            case "POST /api/v1/bugs/batch" -> batch(1, 0);
            case "POST /api/v1/bugs/{id}/comments", "PUT /api/v1/bugs/{id}/comments/{commentId}" -> Map.of("text", "A comment");
            case "PUT /api/v1/bugs/{id}/labels" -> Map.of("labels", List.of("Contract"));
            case "PUT /api/v1/labels/{id}" -> Map.of("name", "Contract");
            case "POST /api/v1/bugs/{id}/links" -> Map.of("kind", "relatedTo", "bugId", 2);
            case "POST /api/v1/notifications/read" -> Map.of("ids", List.of(0));
            case "POST /api/v1/components/batch" -> Map.of("save", List.of(Map.of("id", 1, "name", "Contract")));
            case "POST /api/v1/people/batch" -> Map.of("delete", List.of(5));
            case "POST /api/v1/auth/login" -> Map.of("username", "scooby", "password", "scooby");
            case "POST /api/v1/auth/register" -> REGISTRATION;
            case "POST /api/v1/auth/register/check" -> Map.of("username", "newbie", "firstName", "New", "lastName", "Person");
            default -> null;
        };
    }

    private static boolean isUpload(String template) {
        return template.endsWith("/attachments");
    }

    private static Response send(RequestSpecification request, String method, String path, Object body,
            boolean upload) {
        RequestSpecification ready = request;
        if (upload) {
            ready = ready.contentType(ContentType.MULTIPART)
                    .multiPart("file", "notes.txt", "Seen on the third floor.".getBytes(StandardCharsets.UTF_8), "text/plain");
        } else if (body != null) {
            ready = ready.body(body);
        }
        return ready.request(method, path);
    }

    private static String concrete(String template, int id) {
        return template.replace("{id}", String.valueOf(id)).replace("{index}", "0").replace("{commentId}", "0")
                .replace("{linkId}", "0");
    }

    @Test
    void everyAnswerTheContractDocumentsIsOneTheApiGivesAndFits() {
        ApiSession scooby = scooby();

        // What a logged-in person reads.
        scooby.request().get(API).then().statusCode(200);
        for (String list : List.of("/statuses", "/priorities", "/components", "/people")) {
            scooby.request().get(API + list).then().statusCode(200);
        }
        scooby.request().get(API + "/components/1").then().statusCode(200);
        scooby.request().get(API + "/people/1").then().statusCode(200);
        scooby.request().get(API + "/bugs?status=Assigned&priority=Blocker&sort=id,desc&size=5").then().statusCode(200);
        scooby.request().get(API + "/bugs/1").then().statusCode(200);
        scooby.request().get(API + "/auth/me").then().statusCode(200);

        // Administering components and people.
        int component = scooby.request().body(Map.of("name", "Contract")).post(API + "/components")
                .then().statusCode(201).extract().path("id");
        scooby.request().body(Map.of("name", "Contract two")).put(API + "/components/" + component).then().statusCode(200);
        scooby.request().delete(API + "/components/" + component).then().statusCode(204);
        int person = scooby.request().body(person(true)).post(API + "/people").then().statusCode(201).extract().path("id");
        scooby.request().body(person(false)).put(API + "/people/" + person).then().statusCode(200);
        scooby.request().delete(API + "/people/" + person).then().statusCode(204);
        scooby.request().body(Map.of("save", List.of(Map.of("name", "Batched")))).post(API + "/components/batch")
                .then().statusCode(200);
        scooby.request().body(Map.of("save", List.of(person(true)))).post(API + "/people/batch").then().statusCode(200);

        // Filing, changing and bulk-saving a bug, with an attachment.
        Response filed = scooby.request().body(bug(null)).post(API + "/bugs");
        filed.then().statusCode(201);
        int bug = filed.path("id");
        int version = filed.path("version");
        int changed = scooby.request().body(bug(version)).put(API + "/bugs/" + bug).then().statusCode(200)
                .extract().path("version");
        scooby.request().body(batch(bug, changed)).post(API + "/bugs/batch").then().statusCode(200);
        send(scooby.request(), "POST", API + "/bugs/" + bug + "/attachments", null, true).then().statusCode(201);

        // Commenting on it (W19.S3).
        int comment = scooby.request().body(Map.of("text", "A comment")).post(API + "/bugs/" + bug + "/comments").then()
                .statusCode(201).extract().path("id");
        scooby.request().get(API + "/bugs/" + bug + "/comments").then().statusCode(200);
        // Changing it, then deleting it (W20.S3).
        scooby.request().body(Map.of("text", "A changed comment")).put(API + "/bugs/" + bug + "/comments/" + comment)
                .then().statusCode(200);
        scooby.request().delete(API + "/bugs/" + bug + "/comments/" + comment).then().statusCode(204);
        scooby.request().get(API + "/bugs/" + bug + "/history").then().statusCode(200);
        // Labelling it, and every label listed (W21.S1).
        scooby.request().body(Map.of("labels", List.of("Contract"))).put(API + "/bugs/" + bug + "/labels").then()
                .statusCode(200);
        int labelId = scooby.request().get(API + "/labels").then().statusCode(200).extract().path("[0].id");
        // Tidying it (W21.S3): a rename, then a delete.
        scooby.request().body(Map.of("name", "Contracts")).put(API + "/labels/" + labelId).then().statusCode(200);
        scooby.request().delete(API + "/labels/" + labelId).then().statusCode(204);
        // Linking it to another bug, the links listed, then the link removed (W21.S4).
        int linkId = scooby.request().body(Map.of("kind", "blocks", "bugId", 2)).post(API + "/bugs/" + bug + "/links")
                .then().statusCode(201).extract().path("id");
        scooby.request().get(API + "/bugs/" + bug + "/links").then().statusCode(200);
        scooby.request().delete(API + "/bugs/" + bug + "/links/" + linkId).then().statusCode(204);
        // Watching it, who watches, then stopping (W22.S1).
        scooby.request().put(API + "/bugs/" + bug + "/watch").then().statusCode(200);
        scooby.request().get(API + "/bugs/" + bug + "/watch").then().statusCode(200);
        scooby.request().delete(API + "/bugs/" + bug + "/watch").then().statusCode(200);
        // Notifications, listed, then marked read (W22.S2).
        scooby.request().get(API + "/notifications").then().statusCode(200);
        scooby.request().body(Map.of("ids", List.of(0))).post(API + "/notifications/read").then().statusCode(200);
        // The list as a CSV file (W20.S4).
        scooby.request().get(API + "/bugs/export?status=New").then().statusCode(200).contentType("text/csv");
        scooby.request().get(API + "/bugs/" + bug + "/attachments/0").then().statusCode(200);

        // Someone new checks their first step, then registers.
        anonymous().withToken().request().body(goodBody("POST", API + "/auth/register/check")).post(API + "/auth/register/check")
                .then().statusCode(204);
        anonymous().withToken().request().body(REGISTRATION).post(API + "/auth/register").then().statusCode(201);

        // Every documented refusal, made the way that operation is refused.
        for (OpenApiContract.Answer answer : contract.documented()) {
            String method = answer.method();
            String template = answer.path();
            switch (answer.status()) {
                case "400" -> badInput(scooby, method, template).then().statusCode(400);
                case "401" -> notLoggedIn(method, template).then().statusCode(401);
                case "403" -> send(scooby.withoutToken(), method, concrete(template, 1), goodBody(method, template),
                        isUpload(template)).then().statusCode(403);
                case "404" -> send(scooby.request(), method, concrete(template, NOBODY), goodBody(method, template),
                        isUpload(template)).then().statusCode(404);
                case "409" -> staleVersion(scooby, method, template).then().statusCode(409);
                case "413" -> tooBig(scooby, template).then().statusCode(413);
                default -> {
                    // successes: made above, one by one
                }
            }
        }

        scooby.request().post(API + "/auth/logout").then().statusCode(204);

        Set<OpenApiContract.Answer> missing = new LinkedHashSet<>(contract.documented());
        missing.removeAll(seen);
        assertThat(missing).as("answers the contract documents that no request here got").isEmpty();
    }

    private Response badInput(ApiSession scooby, String method, String template) {
        if (method.equals("GET")) {
            return scooby.request().get(concrete(template, 1) + "?sort=nonsense");
        }
        if (template.contains("{linkId}")) {
            // A link id that isn't a number (W21.S4).
            return scooby.request().request(method, concrete(template.replace("{linkId}", "abc"), 1));
        }
        if (template.contains("{commentId}")) {
            // A comment id that isn't a number (W20.S3).
            return scooby.request().body(goodBody(method, template)).request(method,
                    concrete(template.replace("{commentId}", "abc"), 1));
        }
        if (isUpload(template)) {
            return scooby.request().contentType(ContentType.MULTIPART)
                    .multiPart("other", "not the file part").post(concrete(template, 1));
        }
        ApiSession who = template.startsWith(API + "/auth/") ? anonymous().withToken() : scooby;
        // A batch of nothing is a save of nothing; a row with nothing in it is refused.
        String body = template.endsWith("/components/batch") || template.endsWith("/people/batch") ? "{\"save\": [{}]}"
                : template.endsWith("/notifications/read") ? "{\"ids\": \"all\"}" : "{}";
        return who.request().body(body).request(method, concrete(template, 1));
    }

    private Response notLoggedIn(String method, String template) {
        if (template.equals(API + "/auth/login")) {
            return anonymous().withToken().request().body(Map.of("username", "scooby", "password", "wrong"))
                    .post(template);
        }
        return send(anonymous().withToken().request(), method, concrete(template, 1), goodBody(method, template),
                isUpload(template));
    }

    private Response staleVersion(ApiSession scooby, String method, String template) {
        int current = scooby.request().get(API + "/bugs/2").path("version");
        Object body = template.endsWith("/batch") ? batch(2, current + 7) : bug(current + 7);
        return scooby.request().body(body).request(method, concrete(template, 2));
    }

    private Response tooBig(ApiSession scooby, String template) {
        byte[] overLimit = new byte[2 * 1024 * 1024 + 1];
        return scooby.request().contentType(ContentType.MULTIPART)
                .multiPart("file", "huge.bin", overLimit, "application/octet-stream").post(concrete(template, 1));
    }

    @Test
    void aCreateAnswers201AndItsLocationGivesWhatItAnswered() {
        ApiSession scooby = scooby();

        Response created = scooby.request().body(bug(null)).post(API + "/bugs");

        created.then().statusCode(201).contentType(ContentType.JSON);
        String location = created.header("Location");
        assertThat(location).isEqualTo(base.substring(base.indexOf("/", "http://".length())) + API + "/bugs/"
                + created.path("id"));
        Response again = scooby.request().get(location.substring(location.indexOf(API)));
        assertThat(JSON.readTree(again.asString())).isEqualTo(JSON.readTree(created.asString()));
    }

    @Test
    void aRefusalIsAProblemWithTheFieldsItNames() {
        Response refused = scooby().request().body(Map.of("name", "x")).post(API + "/components");

        refused.then().statusCode(400).contentType("application/problem+json");
        JsonNode problem = JSON.readTree(refused.asString());
        assertThat(problem.get("status").asInt()).isEqualTo(400);
        assertThat(problem.get("errors").get(0).get("field").asString()).isEqualTo("name");
    }

    @Test
    void theContractDescribesRefusalsAsProblemsAndCreatesWithTheirAddress() {
        JsonNode paths = JSON.readTree(contractJson).get("paths");
        for (Map.Entry<String, JsonNode> path : paths.properties()) {
            for (Map.Entry<String, JsonNode> operation : path.getValue().properties()) {
                String where = operation.getKey() + " " + path.getKey();
                for (Map.Entry<String, JsonNode> response : operation.getValue().get("responses").properties()) {
                    String status = response.getKey();
                    JsonNode content = response.getValue().get("content");
                    if (status.startsWith("4")) {
                        assertThat(content.propertyNames()).as(where + " " + status).containsExactly("application/problem+json");
                        assertThat(content.get("application/problem+json").get("schema").get("$ref").asString())
                                .isEqualTo("#/components/schemas/Problem");
                    }
                    if (status.equals("201")) {
                        assertThat(response.getValue().get("headers").has("Location")).as(where).isTrue();
                    }
                    if (status.startsWith("2") && content != null && where.endsWith("/bugs/export")) {
                        // W20.S4: the list as a CSV file, the one download besides an attachment.
                        assertThat(content.propertyNames()).as(where + " " + status).containsExactly("text/csv");
                    } else if (status.startsWith("2") && content != null && !where.contains("{index}")) {
                        assertThat(content.propertyNames()).as(where + " " + status).containsExactly("application/json");
                    }
                }
            }
        }
    }
}
