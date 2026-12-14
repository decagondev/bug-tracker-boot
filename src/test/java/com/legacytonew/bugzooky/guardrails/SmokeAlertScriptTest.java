package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * W9.S7: {@code scripts/smoke-alert.sh}, which the scheduled production smoke run calls, with stand-ins
 * for {@code gh} and {@code curl} first on the PATH. They write down how they were called; the stand-in
 * {@code gh} answers "which alert issue is open" from a file.
 */
class SmokeAlertScriptTest {

    private static final String GIT_BASH = "C:/Program Files/Git/bin/bash.exe";
    private static final String URL = "https://bugs.example.test/examples";

    @TempDir
    Path dir;

    private record Run(int exit, String output) { }

    @BeforeEach
    void standIns() throws IOException {
        tool("gh", """
                #!/usr/bin/env bash
                echo "gh $*" >> "$FAKE_DIR/calls.txt"
                for a in "$@"; do
                  [ "$prev" = "--body-file" ] && cat "$a" >> "$FAKE_DIR/body.txt"
                  prev="$a"
                done
                if [ "$1 $2" = "issue list" ]; then cat "$FAKE_DIR/open-issue.txt" 2>/dev/null; fi
                if [ "$1 $2" = "issue create" ]; then echo "https://github.example/issues/7"; fi
                exit 0
                """);
        tool("curl", """
                #!/usr/bin/env bash
                echo "curl $*" >> "$FAKE_DIR/calls.txt"
                exit 0
                """);
        Files.writeString(dir.resolve("smoke.log"), """
                Smoke checks against https://bugs.example.test/examples (read-only)
                  ok      0.20s  s01EntryUrlLeadsToTheAppsLogin
                  FAIL    0.10s  s04LoginListsTheBugs
                          [login Page[status=503]] expected: 200 but was: 503
                10 checks, 1 failed, 2 skipped, 1.4s in checks
                """);
    }

    private void tool(String name, String script) throws IOException {
        Path file = dir.resolve(name);
        Files.writeString(file, script.replace("\r", ""), StandardCharsets.UTF_8);
        file.toFile().setExecutable(true);
    }

    private Run alert(String arguments, Map<String, String> extra) throws IOException, InterruptedException {
        String bash = new File(GIT_BASH).exists() ? GIT_BASH : "bash";
        String here = dir.toString().replace('\\', '/');
        ProcessBuilder builder = new ProcessBuilder(List.of(bash, "-c",
                "export PATH=$(cd $FAKE_DIR && pwd):$PATH; scripts/smoke-alert.sh " + arguments))
                .redirectErrorStream(true).directory(Path.of("").toAbsolutePath().toFile());
        builder.environment().put("FAKE_DIR", here);
        builder.environment().put("RUN_URL", "https://github.example/runs/42");
        builder.environment().remove("ALERT_WEBHOOK_URL");
        builder.environment().putAll(extra);
        Process p = builder.start();
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(p.waitFor(60, TimeUnit.SECONDS)).isTrue();
        return new Run(p.exitValue(), output);
    }

    private String calls() throws IOException {
        Path calls = dir.resolve("calls.txt");
        return Files.exists(calls) ? Files.readString(calls) : "";
    }

    private String log() {
        return "'" + dir.resolve("smoke.log").toString().replace('\\', '/') + "'";
    }

    @Test
    void theFirstFailureOpensAnIssueWithTheChecksAndTheRun() throws Exception {
        Run run = alert("failed " + URL + " " + log(), Map.of());

        assertThat(run.exit()).as(run.output()).isZero();
        assertThat(calls()).contains("gh issue list --label production-smoke --state open")
                .contains("gh issue create --title Production smoke checks are failing --label production-smoke");
        assertThat(Files.readString(dir.resolve("body.txt"))).contains(URL, "https://github.example/runs/42",
                "FAIL    0.10s  s04LoginListsTheBugs", "expected: 200 but was: 503", "10 checks, 1 failed");
        assertThat(calls()).as("no webhook was given").doesNotContain("curl");
    }

    @Test
    void aFailureWhileTheIssueIsOpenAddsNothing() throws Exception {
        Files.writeString(dir.resolve("open-issue.txt"), "7\n");

        Run run = alert("failed " + URL + " " + log(), Map.of("ALERT_WEBHOOK_URL", "https://hooks.example.test/abc"));

        assertThat(run.exit()).as(run.output()).isZero();
        assertThat(calls()).as("one issue for one outage, and one message").doesNotContain("issue create", "issue comment", "curl");
        assertThat(run.output()).contains("#7 is already open");
    }

    @Test
    void aPassWhileTheIssueIsOpenSaysSoAndClosesIt() throws Exception {
        Files.writeString(dir.resolve("open-issue.txt"), "7\n");

        Run run = alert("passed " + URL, Map.of());

        assertThat(run.exit()).as(run.output()).isZero();
        assertThat(calls()).contains("gh issue close 7 --comment");
        assertThat(calls()).contains("passing again");
    }

    @Test
    void aPassWithNoIssueOpenDoesNothing() throws Exception {
        Run run = alert("passed " + URL, Map.of());

        assertThat(run.exit()).as(run.output()).isZero();
        assertThat(calls()).doesNotContain("issue close", "issue create", "curl");
    }

    @Test
    void withAWebhookTheFirstFailureAndTheRecoveryAreAlsoPosted() throws Exception {
        Map<String, String> hook = Map.of("ALERT_WEBHOOK_URL", "https://hooks.example.test/abc");

        alert("failed " + URL + " " + log(), hook);
        assertThat(calls()).contains("curl").contains("https://hooks.example.test/abc")
                .contains("Production smoke checks are failing").contains(URL);

        Files.writeString(dir.resolve("open-issue.txt"), "7\n");
        Files.delete(dir.resolve("calls.txt"));
        alert("passed " + URL, hook);
        assertThat(calls()).contains("curl").contains("passing again");
    }

    @Test
    void aFailureWithoutItsLogStillAlerts() throws Exception {
        Run run = alert("failed " + URL + " '" + dir.toString().replace('\\', '/') + "/no-such.log'", Map.of());

        assertThat(run.exit()).as(run.output()).isZero();
        assertThat(calls()).contains("gh issue create");
        assertThat(Files.readString(dir.resolve("body.txt"))).contains("No output was kept");
    }

    @Test
    void anythingElseIsRefusedWithTheUsage() throws Exception {
        Run run = alert("maybe " + URL, Map.of());

        assertThat(run.exit()).isEqualTo(2);
        assertThat(run.output()).contains("Usage: scripts/smoke-alert.sh");
        assertThat(calls()).isEmpty();
    }
}
