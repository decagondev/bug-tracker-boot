package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.web.mvc.admin.AdministerController;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** W6.S2: the reference data a client needs to show and fill a bug, as JSON under {@code /api/v1}. */
class ReferenceDataApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private <T> T get(String path, TypeReference<T> type) {
        Page page = web.get(ApiPaths.BASE + path);
        assertThat(page.status()).as(path + " " + page.body()).isEqualTo(200);
        assertThat(page.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/json"));
        return JSON.readValue(page.body(), type);
    }

    @Test
    void componentsAreListedById() {
        loginAsScooby();

        List<Map<String, Object>> components = get("/components", new TypeReference<>() { });

        assertThat(components).hasSize(5).first().isEqualTo(Map.of("id", 0, "name", "Component 0"));
        assertThat(components).extracting(c -> c.get("id")).containsExactly(0, 1, 2, 3, 4);
    }

    @Test
    void peopleAreListedByIdWithoutTheirPasswords() {
        loginAsScooby();

        List<Map<String, Object>> people = get("/people", new TypeReference<>() { });

        assertThat(people).hasSize(6).first().isEqualTo(Map.of("id", 0, "username", "scooby", "firstName", "Scooby",
                "lastName", "Doo", "email", "scooby@mystery.machine.tv"));
        assertThat(people).extracting(p -> p.get("username"))
                .containsExactly("scooby", "shaggy", "scrappy", "daphne", "velma", "fred");
        assertThat(web.get(ApiPaths.BASE + "/people").body()).doesNotContain("password").doesNotContain("$2");
    }

    @Test
    void aDeletedComponentIsNoLongerListed() {
        loginAsScooby();
        web.get(AdministerController.COMPONENTS).formFor("AdministerComponents.action").add("deleteIds", "4").submit("save");

        List<Map<String, Object>> components = get("/components", new TypeReference<>() { });

        assertThat(components).extracting(c -> c.get("id")).containsExactly(0, 1, 2, 3);
    }

    @Test
    void statusesAndPrioritiesComeInTheOrderTheFormsShowThem() {
        loginAsScooby();

        assertThat(get("/statuses", new TypeReference<List<String>>() { }))
                .containsExactly("New", "Assigned", "Resolved", "Closed");
        assertThat(get("/priorities", new TypeReference<List<String>>() { }))
                .containsExactly("Blocker", "Critical", "High", "Medium", "Low", "Trivial");
    }

    @Test
    void everyReferenceListNeedsALogin() {
        for (String path : List.of("/components", "/people", "/statuses", "/priorities")) {
            assertThat(web.get(ApiPaths.BASE + path).status()).as(path).isEqualTo(401);
        }
    }

    @Test
    void theContractDescribesTheReferenceLists() {
        String contract = web.get(ApiPaths.OPENAPI).body();

        assertThat(contract).contains("\"/api/v1/components\"").contains("\"/api/v1/people\"")
                .contains("\"/api/v1/statuses\"").contains("\"/api/v1/priorities\"")
                .contains("\"ComponentDto\"").contains("\"PersonDto\"");
        // A person is never shown with a password; only inputs take one: a new person's (W6.S7), a login's
        // and a registration's (W6.S8).
        tools.jackson.databind.JsonNode schemas = tools.jackson.databind.json.JsonMapper.builder().build()
                .readTree(contract).get("components").get("schemas");
        assertThat(schemas.get("PersonDto").get("properties").has("password")).isFalse();
        assertThat(schemas.propertyStream().filter(e -> e.getValue().path("properties").has("password"))
                .map(java.util.Map.Entry::getKey)).containsExactlyInAnyOrder("PersonInput", "PersonChange", "LoginInput", "RegistrationInput");
    }
}
