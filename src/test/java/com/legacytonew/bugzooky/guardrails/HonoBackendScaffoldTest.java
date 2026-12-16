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
 * The Hono back end's project (W14.S3, ADR-021, {@code backend-hono/}): held to what the React app's is held
 * to (ADR-018): pinned tools, installs from the lockfile, and every check run in CI under the names it has.
 */
class HonoBackendScaffoldTest {

    private static final Path HONO = Path.of("backend-hono");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static JsonNode packageJson() throws Exception {
        return JSON.readTree(Files.readString(HONO.resolve("package.json"), StandardCharsets.UTF_8));
    }

    @Test
    void everyDependencyIsPinnedToOneVersion() throws Exception {
        JsonNode pkg = packageJson();
        List<String> loose = new ArrayList<>();
        for (String section : List.of("dependencies", "devDependencies")) {
            pkg.path(section).propertyStream().filter(e -> !e.getValue().asString().matches("\\d+\\.\\d+\\.\\d+"))
                    .forEach(e -> loose.add(section + "." + e.getKey() + " = " + e.getValue().asString()));
        }

        assertThat(pkg.path("dependencies").has("hono")).as("Hono is a dependency").isTrue();
        assertThat(pkg.path("devDependencies").has("wrangler")).as("wrangler runs it").isTrue();
        assertThat(loose).as("version ranges (an install could pick another version)").isEmpty();
        assertThat(Files.readString(HONO.resolve(".npmrc"), StandardCharsets.UTF_8))
                .contains("save-exact=true").contains("engine-strict=true");
    }

    @Test
    void theLockfileMatchesThePackageAndIsKept() throws Exception {
        JsonNode pkg = packageJson();
        JsonNode lock = JSON.readTree(Files.readString(HONO.resolve("package-lock.json"), StandardCharsets.UTF_8));
        JsonNode root = lock.path("packages").path("");

        assertThat(lock.path("lockfileVersion").asInt()).isEqualTo(3);
        for (String section : List.of("dependencies", "devDependencies")) {
            assertThat(root.path(section)).as("the lockfile's " + section).isEqualTo(pkg.path(section));
        }
    }

    @Test
    void theChecksHaveTheNamesCiRunsAndDevelopmentUsesItsOwnConfig() throws Exception {
        JsonNode scripts = packageJson().path("scripts");

        assertThat(scripts.path("typecheck").asString()).startsWith("tsc ");
        assertThat(scripts.path("lint").asString()).contains("eslint").contains("--max-warnings 0");
        assertThat(scripts.path("format:check").asString()).contains("prettier --check");
        assertThat(scripts.path("test").asString()).contains("vitest run");
        // Without --config, wrangler run from here can pick up the docs site's config at the root (W14.S3).
        assertThat(scripts.path("dev").asString()).contains("wrangler dev").contains("--config wrangler.toml");
        assertThat(Files.readString(HONO.resolve("wrangler.toml"), StandardCharsets.UTF_8))
                .contains("main = \"src/index.ts\"").doesNotContain("dawn-hall");
    }

    @Test
    @SuppressWarnings("unchecked")
    void ciInstallsFromTheLockfileAndRunsEveryCheck() throws Exception {
        Map<String, Object> ci = new Yaml().load(Files.readString(Path.of(".github", "workflows", "ci.yml"),
                StandardCharsets.UTF_8));
        Map<String, Object> job = (Map<String, Object>) ((Map<String, Object>) ci.get("jobs")).get("hono");
        assertThat(job).as("a hono job").isNotNull();
        String runs = String.join("\n", ((List<Map<String, Object>>) job.get("steps")).stream()
                .map(step -> String.valueOf(step.getOrDefault("run", ""))).toList());

        assertThat(runs).contains("npm ci").contains("npm run typecheck").contains("npm run lint")
                .contains("npm run format:check").contains("npm run test");
        assertThat(((Map<String, Object>) job.get("defaults")).toString()).contains("working-directory=backend-hono");
    }

    /**
     * W17.S3: on every commit CI starts both back ends from the seed and compares their answers (the differential
     * run, nothing unexplained), and runs the API's golden files and contract tests against Hono.
     */
    @Test
    @SuppressWarnings("unchecked")
    void ciComparesTheTwoBackEndsAnswerByAnswer() throws Exception {
        Map<String, Object> ci = new Yaml().load(Files.readString(Path.of(".github", "workflows", "ci.yml"),
                StandardCharsets.UTF_8));
        Map<String, Object> job = (Map<String, Object>) ((Map<String, Object>) ci.get("jobs")).get("differential-hono");
        assertThat(job).as("a differential-hono job").isNotNull();
        String runs = String.join("\n", ((List<Map<String, Object>>) job.get("steps")).stream()
                .map(step -> String.valueOf(step.getOrDefault("run", ""))).toList());

        // W17.S4: the app is in both, so its pages and the addresses that lead to them are compared too.
        assertThat(runs).contains("-Pfrontend package").contains("npm run build --prefix frontend");
        assertThat(runs).contains("--spring.profiles.active=dev,test").contains("npm run dev")
                .contains("-Dtest=JavaHonoDifferentialTest")
                .contains("-Ddifferential.java=http://127.0.0.1:18181/examples")
                .contains("-Ddifferential.hono=http://127.0.0.1:8790/examples")
                .contains("-Dtest=ApiGoldenTest,ApiContractTest").contains("-Dapi.external=http://127.0.0.1:8790/examples");
    }

    /**
     * W17.S4: the app is hosted on the Worker {@code lanes} with the live D1 database {@code lanes}; the test hook is
     * never on there (only {@code npm run dev} turns it on), and {@code npm run deploy} builds the app into the
     * Worker's assets, applies the migrations and deploys.
     */
    @Test
    void theWorkerHostsTheAppWithTheLiveDatabaseAndNoTestHook() throws Exception {
        String wrangler = Files.readString(HONO.resolve("wrangler.toml"), StandardCharsets.UTF_8);
        assertThat(wrangler).contains("name = \"lanes\"").contains("database_name = \"lanes\"")
                .doesNotContain("00000000-0000-0000-0000-000000000000").doesNotContain("TEST_HOOK")
                .contains("[assets]").contains("binding = \"ASSETS\"");
        JsonNode scripts = JSON.readTree(Files.readString(HONO.resolve("package.json"), StandardCharsets.UTF_8))
                .path("scripts");
        assertThat(scripts.path("deploy").asString()).isEqualTo("node deploy.js");
        assertThat(scripts.path("dev").asString()).contains("--var TEST_HOOK:on");
        assertThat(Files.readString(HONO.resolve("deploy.js"), StandardCharsets.UTF_8))
                .contains("LANES_BACKEND: 'hono'").contains("'migrations', 'apply', 'lanes', '--remote'")
                .contains("'wrangler', 'deploy'");
    }
}
