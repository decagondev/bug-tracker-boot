package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The React app's scaffold (W7.S1, {@code frontend/}): its tools are pinned, installs are reproducible, and the
 * checks a front-end change has to pass have one name each, the names CI runs.
 */
class FrontendScaffoldTest {

    private static final Path FRONTEND = Path.of("frontend");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static JsonNode packageJson() throws Exception {
        return JSON.readTree(Files.readString(FRONTEND.resolve("package.json"), StandardCharsets.UTF_8));
    }

    @Test
    void everyDependencyIsPinnedToOneVersion() throws Exception {
        JsonNode pkg = packageJson();
        List<String> loose = new ArrayList<>();
        for (String section : List.of("dependencies", "devDependencies")) {
            pkg.path(section).propertyStream().filter(e -> !e.getValue().asString().matches("\\d+\\.\\d+\\.\\d+"))
                    .forEach(e -> loose.add(section + "." + e.getKey() + " = " + e.getValue().asString()));
        }

        assertThat(pkg.path("dependencies").has("react")).as("React is a dependency").isTrue();
        assertThat(pkg.path("devDependencies").has("vite")).as("Vite builds it").isTrue();
        assertThat(pkg.path("devDependencies").has("typescript")).as("TypeScript checks it").isTrue();
        assertThat(loose).as("version ranges (an install could pick another version)").isEmpty();
        assertThat(Files.readString(FRONTEND.resolve(".npmrc"), StandardCharsets.UTF_8))
                .as("npm keeps pinning what is added").contains("save-exact=true").contains("engine-strict=true");
    }

    @Test
    void theLockfileMatchesThePackageAndIsKept() throws Exception {
        JsonNode pkg = packageJson();
        JsonNode lock = JSON.readTree(Files.readString(FRONTEND.resolve("package-lock.json"), StandardCharsets.UTF_8));
        JsonNode root = lock.path("packages").path("");

        assertThat(lock.path("lockfileVersion").asInt()).isEqualTo(3);
        for (String section : List.of("dependencies", "devDependencies")) {
            assertThat(root.path(section)).as("the lockfile's " + section).isEqualTo(pkg.path(section));
        }
        assertThat(Files.readAllLines(Path.of(".gitignore"))).contains("node_modules/");
    }

    @Test
    void theChecksHaveTheNamesCiRuns() throws Exception {
        JsonNode scripts = packageJson().path("scripts");

        assertThat(scripts.path("typecheck").asString()).startsWith("tsc ");
        assertThat(scripts.path("lint").asString()).contains("eslint").contains("--max-warnings 0");
        assertThat(scripts.path("format:check").asString()).contains("prettier --check");
        assertThat(scripts.path("build").asString()).contains("vite build");
        assertThat(packageJson().path("engines").path("node").asString()).isNotEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void ciInstallsFromTheLockfileAndRunsEveryCheck() throws Exception {
        Map<String, Object> ci = new Yaml().load(Files.readString(Path.of(".github", "workflows", "ci.yml"),
                StandardCharsets.UTF_8));
        Map<String, Object> job = (Map<String, Object>) ((Map<String, Object>) ci.get("jobs")).get("frontend");
        assertThat(job).as("a frontend job").isNotNull();
        String runs = String.join("\n", ((List<Map<String, Object>>) job.get("steps")).stream()
                .map(step -> String.valueOf(step.getOrDefault("run", ""))).toList());

        assertThat(runs).contains("npm ci").contains("npm run typecheck").contains("npm run lint")
                .contains("npm run format:check").contains("npm run build");
        assertThat(((Map<String, Object>) job.get("defaults")).toString()).contains("working-directory=frontend");
    }
}
