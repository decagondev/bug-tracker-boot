package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.yaml.snakeyaml.Yaml;

/**
 * W9.S7 (US-24): {@code .github/workflows/smoke-production.yml} runs the read-only smoke checks against
 * production on a schedule and raises the alert when they fail. The alert itself is
 * {@code scripts/smoke-alert.sh} ({@link SmokeAlertScriptTest}).
 */
class SmokeWorkflowTest {

    private static final Path WORKFLOW = Path.of(".github", "workflows", "smoke-production.yml");

    private static String text() throws Exception {
        return Files.readString(WORKFLOW, StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> job() throws Exception {
        Map<String, Object> workflow = new Yaml().load(text());
        return (Map<String, Object>) ((Map<String, Object>) workflow.get("jobs")).get("smoke");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> steps() throws Exception {
        return (List<Map<String, Object>>) job().get("steps");
    }

    private static Map<String, Object> step(String runContains) throws Exception {
        return steps().stream().filter(s -> String.valueOf(s.get("run")).contains(runContains)).findFirst()
                .orElseThrow(() -> new AssertionError("No step runs " + runContains));
    }

    @Test
    void itRunsOnAScheduleAndOnRequestOneRunAtATime() throws Exception {
        assertThat(text()).containsPattern("schedule:\\s+- cron: \"[0-9,]+ \\* \\* \\* \\*\"").contains("workflow_dispatch:");
        assertThat(text()).as("two runs must not both open an issue").contains("group: production-smoke").contains("cancel-in-progress: false");
    }

    @Test
    void itDoesNothingUntilThereIsAProductionToCheck() throws Exception {
        assertThat(String.valueOf(job().get("if"))).contains("vars.PRODUCTION_URL != ''");
    }

    @Test
    @SuppressWarnings("unchecked")
    void itMayWriteIssuesAndNothingElse() throws Exception {
        assertThat(text()).contains("\npermissions:\n  contents: read\n");
        assertThat((Map<String, Object>) job().get("permissions")).containsOnly(Map.entry("contents", "read"), Map.entry("issues", "write"));
        assertThat(steps()).filteredOn(s -> s.containsKey("uses")).allSatisfy(s -> assertThat(String.valueOf(s.get("uses")))
                .as("an official action at a pinned major version").matches("actions/[a-z-]+@v\\d+"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void theChecksAreReadOnlyTriedTwiceAndLogInWithTheMonitoringAccount() throws Exception {
        Map<String, Object> smoke = step("scripts/smoke.sh");
        String run = String.valueOf(smoke.get("run"));

        assertThat(run).contains("\"$TARGET\" --read-only").as("production is never written to").doesNotContain("read-write");
        assertThat(run.split("scripts/smoke\\.sh", -1)).as("a second try before anyone is alerted").hasSize(3);
        assertThat(run.split("scripts/smoke\\.sh \"\\$TARGET\" --read-only", -1)).as("both tries are read-only").hasSize(3);
        assertThat(run).as("the address never becomes part of the script").doesNotContain("${{");
        Map<String, Object> env = (Map<String, Object>) smoke.get("env");
        assertThat(String.valueOf(env.get("SMOKE_USERNAME"))).contains("secrets.SMOKE_USERNAME");
        assertThat(String.valueOf(env.get("SMOKE_PASSWORD"))).contains("secrets.SMOKE_PASSWORD");
        assertThat(String.valueOf(env.get("SMOKE_PASSWORD"))).as("the account is not sent to an address typed in by hand")
                .contains("inputs.url == ''");
        assertThat(smoke.get("continue-on-error")).as("the alert step runs after a failure").isEqualTo(true);
    }

    /**
     * BUG-056: the step pipes the checks into {@code tee} to keep their output. GitHub runs a step with
     * {@code bash -e} and no {@code pipefail}, so the pipe's result was {@code tee}'s and failing checks
     * passed. The step's own script is run here as GitHub runs it, with stand-ins for the checks.
     */
    @Test
    void BUG056_theStepFailsWhenTheChecksFailAndPassesWhenTheyPass(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("step.sh"), String.valueOf(step("scripts/smoke.sh").get("run")).replace("\r", ""));
        Files.createDirectories(dir.resolve("scripts"));
        Files.createDirectories(dir.resolve("bin"));
        Path sleep = dir.resolve("bin/sleep");
        Files.writeString(sleep, "#!/usr/bin/env bash\nexit 0\n");
        sleep.toFile().setExecutable(true);

        assertThat(runStep(dir, "echo 'Nothing answers'; exit 2").exit()).as("nothing answers, twice").isNotZero();
        assertThat(runStep(dir, "echo '10 checks, 1 failed'; exit 1").exit()).as("a check fails, twice").isNotZero();
        Run passes = runStep(dir, "echo '10 checks, 0 failed'; exit 0");
        assertThat(passes.exit()).as(passes.output()).isZero();
        assertThat(Files.readString(dir.resolve("smoke.log"))).as("the output is kept for the alert").contains("10 checks, 0 failed");
        Run second = runStep(dir, "[ -f tried ] && { echo recovered; exit 0; }; touch tried; echo dropped; exit 1");
        assertThat(second.exit()).as("a failure that passes on the second try: " + second.output()).isZero();
        assertThat(Files.readString(dir.resolve("smoke.log"))).as("the second try's output").contains("recovered").doesNotContain("dropped");
    }

    private record Run(int exit, String output) { }

    private static Run runStep(Path dir, String checks) throws Exception {
        Path smoke = dir.resolve("scripts/smoke.sh");
        Files.writeString(smoke, "#!/usr/bin/env bash\n" + checks + "\n");
        smoke.toFile().setExecutable(true);
        String gitBash = "C:/Program Files/Git/bin/bash.exe";
        ProcessBuilder builder = new ProcessBuilder(new java.io.File(gitBash).exists() ? gitBash : "bash", "-e", "step.sh")
                .directory(dir.toFile()).redirectErrorStream(true);
        builder.environment().put("TARGET", "https://bugs.example.test/examples");
        builder.environment().put("BASH_ENV", dir.resolve("bin/path.sh").toString().replace('\\', '/'));
        Files.writeString(dir.resolve("bin/path.sh"), "export PATH=\"$PWD/bin:$PATH\"\n");
        Process p = builder.start();
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(p.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
        return new Run(p.exitValue(), output);
    }

    @Test
    void aBuildProblemIsNotMistakenForAnOutage() throws Exception {
        List<String> runs = steps().stream().map(s -> String.valueOf(s.get("run"))).toList();
        int compile = runs.indexOf(runs.stream().filter(r -> r.contains("test-compile")).findFirst().orElseThrow());
        int smoke = runs.indexOf(runs.stream().filter(r -> r.contains("scripts/smoke.sh")).findFirst().orElseThrow());

        assertThat(compile).as("the tests are compiled in a step of their own, before the checks").isLessThan(smoke);
        assertThat(steps().get(compile).get("continue-on-error")).isNull();
    }

    @Test
    void aFailureAlertsARecoveryClosesTheAlertAndAFailedRunIsRed() throws Exception {
        Map<String, Object> failed = step("scripts/smoke-alert.sh failed");
        Map<String, Object> passed = step("scripts/smoke-alert.sh passed");

        assertThat(String.valueOf(failed.get("if"))).contains("steps.smoke.outcome == 'failure'");
        assertThat(String.valueOf(failed.get("run"))).contains("\"$TARGET\" smoke.log");
        assertThat(String.valueOf(passed.get("if"))).contains("steps.smoke.outcome == 'success'");
        assertThat(String.valueOf(failed.get("env"))).contains("GH_TOKEN", "RUN_URL", "secrets.ALERT_WEBHOOK_URL");
        Map<String, Object> last = steps().get(steps().size() - 1);
        assertThat(String.valueOf(last.get("if"))).contains("steps.smoke.outcome == 'failure'");
        assertThat(String.valueOf(last.get("run"))).contains("exit 1");
    }
}
