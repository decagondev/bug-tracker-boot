package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * W6.S9: the OpenAPI contract is kept in the repository ({@code docs/api/openapi-v1.json}) and the build
 * fails when the API's contract differs from it, so every change to the API's shape is a change to that
 * file, seen in review. To accept a change, run this test with {@code -Dcontract.update=true}: it rewrites
 * the file, which goes in the same commit. Kept with sorted keys and without {@code servers} (the address the
 * app ran at), so it only changes when the contract does. W6.S10's openapi-diff gate reads it too.
 */
class OpenApiSnapshotTest extends BugzookyWebTest {

    static final Path SNAPSHOT = Path.of("docs", "api", "openapi-v1.json");
    private static final Path LATEST = Path.of("target", "contract", "openapi-v1.json");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void theContractIsTheOneKeptInTheRepository() throws IOException {
        String live = canonical(web.get(ApiPaths.OPENAPI).body());

        if (Boolean.getBoolean("contract.update")) {
            Files.createDirectories(SNAPSHOT.getParent());
            Files.writeString(SNAPSHOT, live, StandardCharsets.UTF_8);
        }
        Files.createDirectories(LATEST.getParent());
        Files.writeString(LATEST, live, StandardCharsets.UTF_8);

        assertThat(SNAPSHOT).as("the kept contract; create it with -Dcontract.update=true").exists();
        String kept = Files.readString(SNAPSHOT, StandardCharsets.UTF_8).replace("\r\n", "\n");
        assertThat(firstDifference(kept, live))
                .as("The API's contract differs from %s (the live one is in %s). If the change is meant, run "
                        + "./mvnw test -Dtest=OpenApiSnapshotTest -Dcontract.update=true and commit the file with it.",
                        SNAPSHOT, LATEST)
                .isEmpty();
    }

    @Test
    void theKeptContractIsWrittenTheSameWayEveryTime() {
        String scrambled = "{\"servers\": [{\"url\": \"http://localhost:1/examples\"}], \"b\": [3, {\"z\": 1, \"a\": 2}], \"a\": {}}";

        assertThat(canonical(scrambled)).isEqualTo("""
                {
                  "a" : { },
                  "b" : [ 3, {
                    "a" : 2,
                    "z" : 1
                  } ]
                }
                """);
        assertThat(firstDifference("one\ntwo\n", "one\ntwo\n")).isEmpty();
        assertThat(firstDifference("one\ntwo\n", "one\nthree\n")).isEqualTo("line 2: kept \"two\", now \"three\"");
        assertThat(firstDifference("one\n", "one\ntwo\n")).isEqualTo("line 2: kept \"\", now \"two\"");
    }

    /** The contract as kept: sorted keys at every level, no servers, two-space indents, a final newline. */
    static String canonical(String contract) {
        JsonNode root = JSON.readTree(contract);
        if (root instanceof ObjectNode object) {
            object.remove("servers");
        }
        return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(sorted(root)).replace("\r\n", "\n") + "\n";
    }

    private static JsonNode sorted(JsonNode node) {
        if (node instanceof ObjectNode object) {
            ObjectNode copy = JSON.createObjectNode();
            object.propertyNames().stream().sorted().forEach(name -> copy.set(name, sorted(object.get(name))));
            return copy;
        }
        if (node instanceof ArrayNode array) {
            ArrayNode copy = JSON.createArrayNode();
            array.values().forEach(item -> copy.add(sorted(item)));
            return copy;
        }
        return node;
    }

    /** The first line that differs, as "line n: kept ..., now ...", or empty when none does. */
    static String firstDifference(String kept, String live) {
        List<String> before = new ArrayList<>(List.of(kept.split("\n", -1)));
        List<String> after = new ArrayList<>(List.of(live.split("\n", -1)));
        for (int i = 0; i < Math.max(before.size(), after.size()); i++) {
            String was = i < before.size() ? before.get(i) : "";
            String now = i < after.size() ? after.get(i) : "";
            if (!was.equals(now)) {
                return "line " + (i + 1) + ": kept \"" + was.strip() + "\", now \"" + now.strip() + "\"";
            }
        }
        return "";
    }
}
