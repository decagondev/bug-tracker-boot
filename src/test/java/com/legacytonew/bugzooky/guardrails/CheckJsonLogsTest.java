package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** W9.S6: {@code scripts/CheckJsonLogs.java}, which CI runs on the container's logs, run here on made-up ones. */
class CheckJsonLogsTest {

    private static final String ENTRY = "{\"@timestamp\":\"2026-12-14T06:02:08.354Z\",\"log\":{\"level\":\"INFO\",\"logger\":\"a.B\"},"
            + "\"message\":\"Started with a } and a \\\"quote\\\" in it\",\"ecs\":{\"version\":\"8.11\"}}";

    private record Run(int exit, String output) { }

    private static Run check(String logs) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"),
                Path.of("scripts", "CheckJsonLogs.java").toAbsolutePath().toString()).redirectErrorStream(true).start();
        try (OutputStream in = p.getOutputStream()) {
            in.write(logs.getBytes(StandardCharsets.UTF_8));
        }
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(p.waitFor(60, TimeUnit.SECONDS)).isTrue();
        return new Run(p.exitValue(), output);
    }

    @Test
    void logsOfJsonEntriesPassBlankLinesAside() throws Exception {
        Run run = check(ENTRY + "\n\n" + ENTRY + "\n");

        assertThat(run.exit()).as(run.output()).isZero();
        assertThat(run.output()).contains("JSON logs OK: 2 lines");
    }

    @Test
    void aLineOfPlainTextFailsAndIsShown() throws Exception {
        Run run = check(ENTRY + "\nPicked up JAVA_TOOL_OPTIONS: -Xmx1g\n");

        assertThat(run.exit()).isEqualTo(1);
        assertThat(run.output()).contains("1 of 2 lines", "Picked up JAVA_TOOL_OPTIONS");
    }

    @Test
    void aStackTraceOnItsOwnLinesFails() throws Exception {
        assertThat(check(ENTRY + "\n\tat com.example.Thing.run(Thing.java:12)\n").exit()).isEqualTo(1);
    }

    @Test
    void jsonThatIsNotALogEntryFails() throws Exception {
        assertThat(check("{\"hello\":\"world\"}\n").exit()).as("no timestamp, level or message").isEqualTo(1);
        assertThat(check(ENTRY + ENTRY + "\n").exit()).as("two entries on one line").isEqualTo(1);
        assertThat(check(ENTRY.substring(0, ENTRY.length() - 1) + "\n").exit()).as("cut short").isEqualTo(1);
    }

    @Test
    void noLogsAtAllFail() throws Exception {
        Run run = check("");

        assertThat(run.exit()).isEqualTo(1);
        assertThat(run.output()).contains("no lines to check");
    }
}
