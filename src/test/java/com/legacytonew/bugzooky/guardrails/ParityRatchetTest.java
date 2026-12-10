package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** GR-03 ({@code scripts/CheckParity.java}): 100 % per driver, and passed behaviours never drop. */
class ParityRatchetTest {

    @TempDir
    Path dir;

    @Test
    void aFullScoreAtOrAboveTheFloorPassesAndRaisesIt() throws Exception {
        floor("html.passed=40\n");
        GitRepo.Result r = check(summary("html", 47, 0, "1.0"));
        assertThat(r.exit()).as(r.output()).isZero();
        assertThat(Files.readString(dir.resolve("ratchet.properties"))).contains("html.passed=47");
    }

    @Test
    void aFailingBehaviourFailsEvenAboveTheFloor() throws Exception {
        floor("html.passed=40\n");
        GitRepo.Result r = check(summary("html", 46, 1, "0.9787"));
        assertThat(r.exit()).isEqualTo(1);
        assertThat(r.output()).contains("html scores 97.9 % with 1 failing");
    }

    @Test
    void fewerPassingBehavioursFailEvenAtFullScore() throws Exception {
        floor("html.passed=47\n");
        GitRepo.Result r = check(summary("html", 45, 0, "1.0"));
        assertThat(r.exit()).isEqualTo(1);
        assertThat(r.output()).contains("passes 45 behaviours, fewer than the 47");
    }

    @Test
    void aRecordedDriverThatDidNotRunFailsAndANewDriverIsAdded() throws Exception {
        floor("api.passed=10\nhtml.passed=47\n");
        assertThat(check(summary("html", 47, 0, "1.0")).output()).contains("api is in");
        floor("html.passed=47\n");
        GitRepo.Result r = check(summary("html", 47, 0, "1.0") + "," + summary("api", 3, 0, "null"));
        assertThat(r.exit()).as(r.output()).isZero();
        assertThat(Files.readString(dir.resolve("ratchet.properties"))).contains("api.passed=3", "html.passed=47");
    }

    @Test
    void aMissingScorecardIsAnError() throws Exception {
        Process p = process(dir.resolve("missing.json"));
        assertThat(p.waitFor()).isEqualTo(2);
    }

    private static String summary(String driver, int passed, int failed, String score) {
        return "{\"driver\" : \"" + driver + "\", \"behaviours\" : 50, \"passed\" : " + passed + ", \"failed\" : " + failed
                + ", \"deviations\" : 0, \"notCovered\" : 1, \"notApplicable\" : 2, \"score\" : " + score
                + ", \"scenariosRun\" : 89, \"scenariosTotal\" : 90}";
    }

    private void floor(String text) throws Exception {
        Files.writeString(dir.resolve("ratchet.properties"), text);
    }

    private GitRepo.Result check(String summaries) throws Exception {
        Path card = dir.resolve("scorecard.json");
        Files.writeString(card, "{\"generatedAt\" : \"x\", \"drivers\" : [ {\"name\" : \"html\"} ], \"summaries\" : [ "
                + summaries + " ], \"behaviours\" : [ {\"id\" : \"BHV-001\", \"cells\" : {\"html\" : \"PASS\"}} ]}",
                StandardCharsets.UTF_8);
        Process p = process(card);
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new GitRepo.Result(p.waitFor(), out);
    }

    private Process process(Path card) throws Exception {
        return new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"),
                Path.of("scripts", "CheckParity.java").toAbsolutePath().toString(), card.toString(),
                dir.resolve("ratchet.properties").toString()).redirectErrorStream(true).start();
    }
}
