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
                .contains("npm run format:check").contains("npm run build").contains("npm run test:coverage")
                .contains("npm run size")
                .contains("npm run api:check");
        assertThat(((Map<String, Object>) job.get("defaults")).toString()).contains("working-directory=frontend");
    }

    /** W7.S2: the app is built for its address in the jar, and the dev server sends API calls to Spring. */
    @Test
    void viteBuildsForTheAppsAddressAndProxiesTheApiInDevelopment() throws Exception {
        String config = Files.readString(FRONTEND.resolve("vite.config.ts"), StandardCharsets.UTF_8);

        assertThat(config).contains("base: '/examples/app/'");
        assertThat(config).containsPattern("'/examples/api'\\s*:\\s*\\{?\\s*(target:\\s*)?backend");
        // W17.S1, ADR-021: LANES_BACKEND picks the back end (Java on 8080 by default), LANES_API another address.
        assertThat(config).contains("chooseBackend(process.env)");
        String backend = Files.readString(FRONTEND.resolve("backend.ts"), StandardCharsets.UTF_8);
        assertThat(backend).contains("java: { name: 'java', api: 'http://localhost:8080', outDir: 'dist' }");
        assertThat(backend).contains("env.LANES_API");
    }

    /** W7.S2: {@code -Pfrontend} installs from the lockfile, builds, and puts the build where the jar serves it. */
    @Test
    void theFrontendProfileBuildsTheAppIntoTheJar() throws Exception {
        String pom = Files.readString(Path.of("pom.xml"), StandardCharsets.UTF_8);
        int start = pom.indexOf("<id>frontend</id>");
        assertThat(start).as("a frontend profile").isPositive();
        String profile = pom.substring(start, pom.indexOf("</profile>", start));

        assertThat(profile).contains("<argument>ci</argument>").contains("<argument>build</argument>")
                .contains("<workingDirectory>${project.basedir}/frontend</workingDirectory>")
                .contains("<directory>${project.basedir}/frontend/dist</directory>")
                .contains("<outputDirectory>${project.build.outputDirectory}/static/app</outputDirectory>")
                // W17.S1: the jar gets the Java back end's build, whatever LANES_BACKEND is set to.
                .contains("<LANES_BACKEND>java</LANES_BACKEND>");
    }

    @Test
    @SuppressWarnings("unchecked")
    void ciPackagesTheJarWithTheAppAndChecksItServesIt() throws Exception {
        Map<String, Object> ci = new Yaml().load(Files.readString(Path.of(".github", "workflows", "ci.yml"),
                StandardCharsets.UTF_8));
        Map<String, Object> job = (Map<String, Object>) ((Map<String, Object>) ci.get("jobs")).get("frontend");
        String runs = String.join("\n", ((List<Map<String, Object>>) job.get("steps")).stream()
                .map(step -> String.valueOf(step.getOrDefault("run", ""))).toList());

        assertThat(runs).contains("-Pfrontend").contains("CheckPackagedJar.java").contains("--with-app");
    }

    /** W7.S2: Maven Central sometimes refuses a runner's first download; the wrapper's wget retries. */
    @Test
    @SuppressWarnings("unchecked")
    void ciRetriesTheMavenDownload() throws Exception {
        Map<String, Object> ci = new Yaml().load(Files.readString(Path.of(".github", "workflows", "ci.yml"),
                StandardCharsets.UTF_8));

        assertThat(String.valueOf(((Map<String, Object>) ci.get("env")).get("WGETRC"))).endsWith("/.github/wgetrc");
        assertThat(Files.readString(Path.of(".github", "wgetrc"), StandardCharsets.UTF_8))
                .contains("tries = ").contains("retry_on_http_error = ").contains("429");
    }

    /**
     * W7.S3: the client's types are generated from the kept contract, and a contract change that isn't carried
     * into them fails CI. The one override lets openapi-typescript (peer: TypeScript 5) use the pinned TypeScript.
     */
    @Test
    void theClientsTypesComeFromTheKeptContract() throws Exception {
        JsonNode pkg = packageJson();
        String generate = pkg.path("scripts").path("api:types").asString();

        assertThat(generate).isEqualTo("openapi-typescript ../docs/api/openapi-v1.json -o src/api/schema.d.ts");
        assertThat(pkg.path("scripts").path("api:check").asString()).isEqualTo(generate + " --check");
        assertThat(Files.exists(FRONTEND.resolve("src/api/schema.d.ts"))).as("the generated types are kept").isTrue();
        assertThat(pkg.path("scripts").path("test").asString()).isEqualTo("vitest run");
        assertThat(pkg.path("overrides").toString()).isEqualTo("{\"openapi-typescript\":{\"typescript\":\"$typescript\"}}");
    }

    /**
     * W7.S6: tests answer the app's requests with MSW and refuse any request no handler answers; end-to-end
     * tests run in an installed Chrome (nothing downloaded), on every docs-site page (GR-17) and the app, in CI.
     */
    @Test
    @SuppressWarnings("unchecked")
    void endToEndTestsRunInAnInstalledBrowserInCiAndUnitTestsUseMsw() throws Exception {
        assertThat(packageJson().path("scripts").path("e2e").asString()).isEqualTo("playwright test");
        String config = Files.readString(FRONTEND.resolve("playwright.config.ts"), StandardCharsets.UTF_8);
        assertThat(config).contains("channel: process.env.PW_CHANNEL ?? 'chrome'").contains("testMatch: '*.e2e.ts'")
                .contains("name: 'docs-site'").contains("name: 'app'")
                .contains("resolve(import.meta.dirname, '../dist/docs-site')").contains("jwebserver -d \"${DOCS_SITE}\"");
        assertThat(Files.readString(FRONTEND.resolve("src/test/server.ts"), StandardCharsets.UTF_8))
                .contains("onUnhandledFrame: 'error'");

        Map<String, Object> ci = new Yaml().load(Files.readString(Path.of(".github", "workflows", "ci.yml"),
                StandardCharsets.UTF_8));
        Map<String, Object> job = (Map<String, Object>) ((Map<String, Object>) ci.get("jobs")).get("frontend");
        List<Map<String, Object>> steps = (List<Map<String, Object>>) job.get("steps");
        String runs = String.join("\n", steps.stream().map(step -> String.valueOf(step.getOrDefault("run", ""))).toList());
        assertThat(runs).contains("BuildDocsSite.java").contains("npm run e2e");
        assertThat(runs.indexOf("BuildDocsSite.java")).as("the site is built before it is checked")
                .isLessThan(runs.indexOf("npm run e2e"));
        assertThat(runs.indexOf("-Pfrontend")).as("the jar is built before the app is checked")
                .isLessThan(runs.indexOf("npm run e2e"));
        assertThat(steps.stream().filter(step -> "npm run e2e".equals(step.get("run"))).findFirst().orElseThrow()
                .get("env").toString()).contains("PW_CHANNEL=chrome");
    }

    /**
     * W17.S2 (ADR-021): the app's browser suites run on either back end, picked by LANES_BACKEND, and CI runs
     * them on Hono too: the app built into the Worker's assets and served by {@code wrangler dev}, its data reset
     * before the run.
     */
    @Test
    @SuppressWarnings("unchecked")
    void theBrowserSuitesRunOnBothBackEndsInCi() throws Exception {
        String config = Files.readString(FRONTEND.resolve("playwright.config.ts"), StandardCharsets.UTF_8);
        assertThat(config).contains("chooseBackend(process.env)").contains("npm --prefix ../backend-hono run dev")
                .contains("globalSetup: './e2e/reset.ts'");
        assertThat(Files.readString(FRONTEND.resolve("e2e/reset.ts"), StandardCharsets.UTF_8))
                .contains("/examples/__test/reset");

        Map<String, Object> ci = new Yaml().load(Files.readString(Path.of(".github", "workflows", "ci.yml"),
                StandardCharsets.UTF_8));
        Map<String, Object> job = (Map<String, Object>) ((Map<String, Object>) ci.get("jobs")).get("frontend-hono");
        assertThat(job).as("a CI job for the browser suites on Hono").isNotNull();
        List<Map<String, Object>> steps = (List<Map<String, Object>>) job.get("steps");
        String runs = String.join("\n", steps.stream().map(step -> String.valueOf(step.getOrDefault("run", ""))).toList());
        assertThat(runs).contains("npm ci --prefix ../backend-hono").contains("npx playwright test --project app --project a11y");
        Map<String, Object> e2e = steps.stream()
                .filter(step -> String.valueOf(step.get("run")).contains("npx playwright test")).findFirst().orElseThrow();
        assertThat(e2e.get("env").toString()).contains("LANES_BACKEND=hono").contains("PW_CHANNEL=chrome");
    }

    /**
     * W8.S10 (GR-15): every screen has an approved picture at each width and in the dark theme, for every platform that has any; a
     * plain run never writes one (a missing picture fails), and the pictures' own project runs with the rest.
     */
    @Test
    void everyScreenHasAnApprovedPictureAtEachWidthAndAPlainRunWritesNone() throws Exception {
        String config = Files.readString(FRONTEND.resolve("playwright.config.ts"), StandardCharsets.UTF_8);
        assertThat(config).contains("name: 'visual'").contains("updateSnapshots: process.env.VISUAL_WRITE ? 'all' : 'none'")
                .contains("snapshotPathTemplate: '{testDir}/visual/{platform}/{arg}{ext}'").contains("maxDiffPixels: 50,");
        assertThat(packageJson().path("scripts").path("e2e:approve").asString()).contains("--project visual");

        String test = Files.readString(FRONTEND.resolve("e2e/visual.e2e.ts"), StandardCharsets.UTF_8);
        List<String> screens = new ArrayList<>();
        var names = java.util.regex.Pattern.compile("\\{\\s*name: '([a-z-]+)',\\s*path:").matcher(test);
        while (names.find()) {
            screens.add(names.group(1));
        }
        assertThat(screens).contains("login", "register", "bug-list", "add-bug", "edit-bug", "bulk-add", "admin", "not-found", "bug-board");
        // Each screen at both widths in the light theme, and once in the dark theme (W11.S9).
        List<String> expected = screens.stream()
                .flatMap(s -> java.util.stream.Stream.of(s + "-dark.png", s + "-desktop.png", s + "-phone.png"))
                .sorted().toList();
        List<Path> platforms;
        try (var folders = Files.list(FRONTEND.resolve("e2e/visual"))) {
            platforms = folders.filter(Files::isDirectory).toList();
        }
        assertThat(platforms).extracting(p -> p.getFileName().toString()).contains(PICTURE_PLATFORMS);
        assertThat(Files.readString(Path.of(".github", "workflows", "ci.yml"), StandardCharsets.UTF_8))
                .as("CI checks the pictures; it never writes them").doesNotContain("VISUAL_WRITE");
        for (Path platform : platforms) {
            try (var files = Files.list(platform)) {
                assertThat(files.map(p -> p.getFileName().toString()).sorted().toList()).as("pictures for " + platform)
                        .isEqualTo(expected);
            }
        }
    }

    /** The platforms whose pictures are approved: a developer's Windows machine, and CI's Linux runner. */
    private static final String[] PICTURE_PLATFORMS = {"win32", "linux"};

    /**
     * W7.S7 (GR-13): CI fails under 80 % coverage of the app's code and when the built app is over its size
     * budget, checked after the build.
     */
    @Test
    @SuppressWarnings("unchecked")
    void ciHoldsCoverageAndTheBundleToTheirFloors() throws Exception {
        JsonNode scripts = packageJson().path("scripts");
        assertThat(scripts.path("test:coverage").asString()).isEqualTo("vitest run --coverage");
        assertThat(scripts.path("size").asString()).isEqualTo("node scripts/bundle-budget.ts");
        String vite = Files.readString(FRONTEND.resolve("vite.config.ts"), StandardCharsets.UTF_8);
        assertThat(vite).contains("thresholds: { lines: 80, statements: 80, functions: 80, branches: 80 }")
                .contains("include: ['src/**/*.{ts,tsx}']");
        assertThat(Files.readString(FRONTEND.resolve("scripts/bundle-budget.ts"), StandardCharsets.UTF_8))
                .contains("BUDGET_KB = { firstLoad: 130, allScripts: 250, styles: 6 }");

        Map<String, Object> ci = new Yaml().load(Files.readString(Path.of(".github", "workflows", "ci.yml"),
                StandardCharsets.UTF_8));
        Map<String, Object> job = (Map<String, Object>) ((Map<String, Object>) ci.get("jobs")).get("frontend");
        List<String> runs = ((List<Map<String, Object>>) job.get("steps")).stream()
                .map(step -> String.valueOf(step.getOrDefault("run", ""))).toList();
        assertThat(runs).contains("npm run test:coverage").doesNotContain("npm test");
        assertThat(runs.indexOf("npm run build")).as("the budget checks the build").isLessThan(runs.indexOf("npm run size"));
    }
}
