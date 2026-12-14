package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.web.security.PublicEndpoint;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.multipart.MultipartFile;

/**
 * W6.S9: the rules that write the API's conventions into its contract, for handlers the API doesn't have
 * yet as well as the ones it has (those are held to the contract by {@link ApiContractTest}).
 */
class ApiContractConventionsTest {

    record Row(Integer id, Integer version) {
    }

    record Rows(List<Row> rows) {
    }

    record Plain(String name) {
    }

    record Outer(Plain plain, List<Row> rows) {
    }

    @PublicEndpoint
    static class OpenToAll {
        @GetMapping("/{id}")
        String read(@PathVariable int id) {
            return "";
        }
    }

    static class Handlers {
        @PutMapping("/{id}")
        String change(@PathVariable int id, @RequestBody Rows rows) {
            return "";
        }

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        ResponseEntity<String> create(@RequestBody Row row) {
            return null;
        }

        @PostMapping
        @ResponseStatus(HttpStatus.ACCEPTED)
        String accept(@RequestBody Row row) {
            return "";
        }

        @PostMapping
        String upload(@RequestPart MultipartFile file) {
            return "";
        }

        @GetMapping
        String list() {
            return "";
        }
    }

    private static HandlerMethod handler(Object bean, String name) {
        return java.util.Arrays.stream(bean.getClass().getDeclaredMethods()).filter(m -> m.getName().equals(name))
                .findFirst().map(m -> new HandlerMethod(bean, m)).orElseThrow();
    }

    @Test
    void aClassMarkedPublicNeedsNoLogin() {
        assertThat(ApiContractConventions.refusals(handler(new OpenToAll(), "read"))).containsExactly("404");
    }

    @Test
    void aChangeCarryingAVersionCanConflictButACreateCannot() {
        assertThat(ApiContractConventions.refusals(handler(new Handlers(), "change")))
                .containsExactly("400", "401", "403", "404", "409");
        assertThat(ApiContractConventions.refusals(handler(new Handlers(), "create")))
                .containsExactly("400", "401", "403");
        assertThat(ApiContractConventions.refusals(handler(new Handlers(), "accept")))
                .as("only a 201 marks a create").containsExactly("400", "401", "403", "409");
    }

    @Test
    void anUploadCanBeTooBigAndAReadWithoutInputCanOnlyNeedALogin() {
        assertThat(ApiContractConventions.refusals(handler(new Handlers(), "upload")))
                .containsExactly("400", "401", "403", "413");
        assertThat(ApiContractConventions.refusals(handler(new Handlers(), "list"))).containsExactly("401");
    }

    @Test
    void aVersionIsFoundInARecordOrTheRecordsItHolds() {
        assertThat(ApiContractConventions.carriesVersion(Row.class)).isTrue();
        assertThat(ApiContractConventions.carriesVersion(Rows.class)).isTrue();
        assertThat(ApiContractConventions.carriesVersion(Outer.class)).isTrue();
        assertThat(ApiContractConventions.carriesVersion(Plain.class)).isFalse();
        assertThat(ApiContractConventions.carriesVersion(String.class)).isFalse();
    }

    @Test
    void theRecordsAnAnswerHoldsAreFoundThroughListsAndFields() {
        Map<String, Class<?>> found = new HashMap<>();

        ApiContractConventions.collectRecords(Outer.class, found);

        assertThat(found).containsOnlyKeys("Outer", "Plain", "Row");
    }

    @Test
    void aContractWithoutComponentsGetsTheProblemSchema() {
        io.swagger.v3.oas.models.OpenAPI contract = new io.swagger.v3.oas.models.OpenAPI();

        new ApiContractConventions().problemSchemaAndAnswerFields().customise(contract);

        assertThat(contract.getComponents().getSchemas()).containsOnlyKeys("Problem");
        assertThat(contract.getComponents().getSchemas().get("Problem").getRequired()).containsExactly("title", "status");
    }

    @Test
    void aFieldTheSchemaLeavesOutIsNeitherRequiredNorChanged() {
        io.swagger.v3.oas.models.media.Schema<Object> schema = new io.swagger.v3.oas.models.media.ObjectSchema()
                .addProperty("version", new io.swagger.v3.oas.models.media.IntegerSchema());

        ApiContractConventions.describeFields(schema, Row.class);

        assertThat(schema.getRequired()).containsExactly("version");
        assertThat(schema.getProperties()).containsOnlyKeys("version");
        assertThat(schema.getProperties().get("version").getTypes()).containsExactly("integer", "null");
    }

    /**
     * W6.S10: springdoc names a schema by its class's simple name, so two records of the same name (two nested
     * {@code Row}s, say) would be one schema in the contract, and one of them described wrongly.
     */
    @Test
    void noTwoClassesOfTheApiShareASimpleName() {
        var classes = new com.tngtech.archunit.core.importer.ClassFileImporter()
                .withImportOption(com.tngtech.archunit.core.importer.ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ApiPaths.class.getPackageName());
        java.util.Map<String, List<String>> byName = new java.util.TreeMap<>();
        classes.stream().filter(c -> !c.isAnonymousClass() && !c.getSimpleName().isEmpty())
                .forEach(c -> byName.computeIfAbsent(c.getSimpleName(), n -> new java.util.ArrayList<>()).add(c.getName()));

        assertThat(byName.entrySet().stream().filter(e -> e.getValue().size() > 1).map(Object::toString)).isEmpty();
    }
}
