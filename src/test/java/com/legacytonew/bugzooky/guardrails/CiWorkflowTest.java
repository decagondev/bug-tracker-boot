package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/**
 * The CI pipeline (W1.S13, {@code .github/workflows/ci.yml}): stages run in the planned order, every
 * guardrail meant for CI has a step, and every script, test class and Maven profile it names exists.
 */
class CiWorkflowTest {

    private static final Path WORKFLOW = Path.of(".github", "workflows", "ci.yml");

    @SuppressWarnings("unchecked")
    private static Map<String, Object> jobs() throws Exception {
        Map<String, Object> ci = new Yaml().load(Files.readString(WORKFLOW, StandardCharsets.UTF_8));
        return (Map<String, Object>) ci.get("jobs");
    }

    @SuppressWarnings("unchecked")
    private static Object needs(String job) throws Exception {
        return ((Map<String, Object>) jobs().get(job)).get("needs");
    }

    @Test
    void stagesRunInOrderGuardrailsThenSmokeThenBuild() throws Exception {
        assertThat(jobs()).containsKeys("guardrails", "smoke", "build", "security", "docs", "baseline", "mutation", "container");
        assertThat(needs("guardrails")).isNull();
        assertThat(needs("smoke")).isEqualTo("guardrails");
        assertThat(needs("build")).isEqualTo("smoke");
        assertThat(needs("security")).isEqualTo("guardrails");
        assertThat(needs("baseline")).isEqualTo("build");
        assertThat(needs("mutation")).as("GR-07, W2.S7").isEqualTo("smoke");
        assertThat(needs("container")).as("W9.S6: the image is checked once the smoke checks pass").isEqualTo("smoke");
    }

    @Test
    @SuppressWarnings("unchecked")
    void theBuildRunsOnTheSupportedJdks() throws Exception {
        Map<String, Object> build = (Map<String, Object>) jobs().get("build");
        Map<String, Object> matrix = (Map<String, Object>) ((Map<String, Object>) build.get("strategy")).get("matrix");
        // W4.S3: the code targets Java 21, so the oldest JDK is 21; 25 is the newest LTS, as on the dev machine
        assertThat((List<Object>) matrix.get("java")).containsExactly("21", "25");
    }

    @Test
    void everyGuardrailMeantForCiHasAStep() throws Exception {
        String text = Files.readString(WORKFLOW, StandardCharsets.UTF_8);
        Set<String> named = new TreeSet<>();
        Matcher m = Pattern.compile("GR-\\d{2}").matcher(text);
        while (m.find()) {
            named.add(m.group());
        }
        assertThat(named).containsAll(List.of("GR-01", "GR-02", "GR-03", "GR-04", "GR-05", "GR-06", "GR-07", "GR-08",
                "GR-09", "GR-10", "GR-11", "GR-12", "GR-14", "GR-17"));
    }

    @Test
    void everyScriptTestAndProfileItNamesExists() throws Exception {
        String text = Files.readString(WORKFLOW, StandardCharsets.UTF_8);
        List<String> missing = new ArrayList<>();
        Matcher scripts = Pattern.compile("scripts/[\\w.-]+").matcher(text);
        while (scripts.find()) {
            if (!Files.exists(Path.of(scripts.group()))) {
                missing.add(scripts.group());
            }
        }
        Matcher tests = Pattern.compile("-Dtest=(\\w+)").matcher(text);
        while (tests.find()) {
            try (var files = Files.walk(Path.of("src", "test"))) {
                String name = tests.group(1) + ".java";
                if (files.noneMatch(p -> p.getFileName().toString().equals(name))) {
                    missing.add(name);
                }
            }
        }
        Matcher profiles = Pattern.compile("-P(\\w+)").matcher(text);
        String pom = Files.readString(Path.of("pom.xml"), StandardCharsets.UTF_8);
        while (profiles.find()) {
            if (!pom.contains("<id>" + profiles.group(1) + "</id>")) {
                missing.add("profile " + profiles.group(1));
            }
        }
        assertThat(missing).isEmpty();
    }

    @Test
    void actionsArePinnedAndPermissionsAreReadOnly() throws Exception {
        String text = Files.readString(WORKFLOW, StandardCharsets.UTF_8);
        Matcher uses = Pattern.compile("uses: ([\\w./-]+)@(\\S+)").matcher(text);
        int count = 0;
        while (uses.find()) {
            count++;
            assertThat(uses.group(2)).as(uses.group(1)).matches("v\\d+|[0-9a-f]{40}");
        }
        assertThat(count).isGreaterThan(5);
        assertThat(text).contains("permissions:\n  contents: read");
    }

    /** W9.S6: the container image is started, checked from outside and always taken down. */
    @Test
    @SuppressWarnings("unchecked")
    void theContainerJobChecksTheRunningImageAndCleansUp() throws Exception {
        List<Map<String, Object>> steps = (List<Map<String, Object>>) ((Map<String, Object>) jobs().get("container")).get("steps");
        List<String> runs = steps.stream().map(s -> String.valueOf(s.get("run"))).toList();

        assertThat(runs).anySatisfy(r -> assertThat(r).contains("-Pfrontend package"));
        assertThat(runs).anySatisfy(r -> assertThat(r).contains("docker compose --profile app up").contains("--build").contains("--wait"));
        assertThat(runs).anySatisfy(r -> assertThat(r).contains("scripts/smoke.sh http://localhost:8080/examples"));
        assertThat(runs).anySatisfy(r -> assertThat(r).contains("ExternalParityTest").contains("-Dparity.external=http://localhost:8080/examples"));
        // W14.S2, ADR-021: the API golden files and contract tests against the running image, as any back end.
        assertThat(runs).anySatisfy(r -> assertThat(r).contains("ApiGoldenTest").contains("ApiContractTest")
                .contains("-Dapi.external=http://localhost:8080/examples"));
        assertThat(runs).anySatisfy(r -> assertThat(r).contains("java scripts/CheckJsonLogs.java"));
        assertThat(steps).filteredOn(s -> String.valueOf(s.get("run")).contains("down -v")).singleElement()
                .satisfies(s -> assertThat(String.valueOf(s.get("if"))).isEqualTo("always()"));
    }

    /** W6.S9: when the contract snapshot check fails, the run keeps the live contract to compare. */
    /** W8.S9: the parity suite runs with the browser driver too, on the app the job built, in the runner's Chrome. */
    @Test
    @SuppressWarnings("unchecked")
    void theFrontendJobRunsTheParitySuiteAgainstTheApp() throws Exception {
        List<Map<String, Object>> steps = (List<Map<String, Object>>) ((Map<String, Object>) jobs().get("frontend")).get("steps");
        Map<String, Object> parity = steps.stream().filter(s -> String.valueOf(s.get("run")).contains("ParityTest"))
                .findFirst().orElseThrow(() -> new AssertionError("No parity step in the frontend job"));

        assertThat(String.valueOf(parity.get("run"))).contains("-Pfrontend,spa").contains("SpaDriverContractTest")
                .as("W9.S2: the route switch is tried in the browser too").contains("RouteSwitchInChromeTest");
        assertThat((Map<String, Object>) parity.get("env")).containsEntry("PW_CHANNEL", "chrome");
    }

    @Test
    void theBuildKeepsTheLiveContractForTheSnapshotCheck() throws Exception {
        String text = Files.readString(WORKFLOW, StandardCharsets.UTF_8);

        assertThat(text).contains("path: target/contract/").contains("docs/api/openapi-v1.json");
        assertThat(text.indexOf("path: target/contract/")).isGreaterThan(text.indexOf("run: ./mvnw $MAVEN_ARGS verify"));
    }

    /**
     * Every job that runs Maven caches the Maven the wrapper downloads and fetches it, retried, before its first
     * Maven step: Maven Central refuses some runners for a while, and wget's own retries weren't enough.
     */
    /**
     * ENV-006 (W8.S8): Maven Central sometimes answers a runner 429, too many requests, while a job downloads
     * plugins that the shared repository cache lacks. Maven retries a 429 or 503 three times, five seconds
     * apart, by default, which wasn't enough; every Maven run in CI retries for longer.
     */
    @Test
    @SuppressWarnings("unchecked")
    void mavenRetriesCentralsRefusalsForLonger() throws Exception {
        Map<String, Object> ci = new Yaml().load(Files.readString(WORKFLOW, StandardCharsets.UTF_8));
        String args = String.valueOf(((Map<String, Object>) ci.get("env")).get("MAVEN_ARGS"));
        java.util.regex.Matcher count = java.util.regex.Pattern
                .compile("-Daether\\.connector\\.http\\.retryHandler\\.count=(\\d+)").matcher(args);
        java.util.regex.Matcher interval = java.util.regex.Pattern
                .compile("-Daether\\.connector\\.http\\.retryHandler\\.interval=(\\d+)").matcher(args);
        assertThat(count.find()).as(args).isTrue();
        assertThat(interval.find()).as(args).isTrue();
        assertThat(Integer.parseInt(count.group(1))).isGreaterThanOrEqualTo(6);
        assertThat(Integer.parseInt(interval.group(1))).as("milliseconds").isGreaterThanOrEqualTo(10_000);
        assertThat(args).contains("-Daether.connector.http.retryHandler.serviceUnavailable=429,503");
        for (Object job : jobs().values()) {
            for (Map<String, Object> step : (List<Map<String, Object>>) ((Map<String, Object>) job).get("steps")) {
                String run = String.valueOf(step.getOrDefault("run", ""));
                if (run.contains("./mvnw ") && !run.contains("./mvnw -q -v")) {
                    assertThat(run).as("every Maven run takes MAVEN_ARGS").contains("$MAVEN_ARGS");
                }
            }
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyJobThatRunsMavenCachesAndFetchesTheWrappersMavenFirst() throws Exception {
        List<String> checked = new ArrayList<>();
        for (Map.Entry<String, Object> job : jobs().entrySet()) {
            List<Map<String, Object>> steps = (List<Map<String, Object>>) ((Map<String, Object>) job.getValue()).get("steps");
            int firstMaven = -1;
            int cache = -1;
            int fetch = -1;
            for (int i = 0; i < steps.size(); i++) {
                Map<String, Object> step = steps.get(i);
                String run = String.valueOf(step.getOrDefault("run", ""));
                String with = String.valueOf(step.getOrDefault("with", ""));
                if (String.valueOf(step.get("uses")).startsWith("actions/cache@") && with.contains("~/.m2/wrapper")
                        && with.contains("maven-wrapper.properties")) {
                    cache = i;
                } else if (run.contains("for i in") && run.contains("./mvnw -q -v")) {
                    fetch = i;
                } else if (run.contains("./mvnw") && firstMaven < 0) {
                    firstMaven = i;
                }
            }
            if (firstMaven < 0) {
                continue;
            }
            checked.add(job.getKey());
            assertThat(cache).as("%s caches the wrapper's Maven", job.getKey()).isBetween(0, fetch);
            assertThat(fetch).as("%s fetches it before its first Maven step", job.getKey()).isBetween(0, firstMaven);
        }
        assertThat(checked).contains("build", "docs", "frontend", "mutation");
    }
}
