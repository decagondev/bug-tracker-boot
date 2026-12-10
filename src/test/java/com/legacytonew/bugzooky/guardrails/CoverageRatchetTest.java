package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** GR-06 ({@code scripts/CoverageRatchet.java}): coverage may rise (the floor follows) but never drop. */
class CoverageRatchetTest {

    @TempDir
    Path dir;

    @Test
    void aDropBelowTheFloorFails() throws Exception {
        floor("90.00");
        GitRepo.Result r = ratchet(report(850, 150)); // 85 %
        assertThat(r.exit()).isEqualTo(1);
        assertThat(r.output()).contains("dropped from 90.00 % to 85.00 %");
        assertThat(Files.readString(dir.resolve("ratchet.properties"))).contains("=90.00");
    }

    @Test
    void aRiseRaisesTheFloor() throws Exception {
        floor("80.00");
        GitRepo.Result r = ratchet(report(9125, 875)); // 91.25 %
        assertThat(r.exit()).isZero();
        assertThat(Files.readString(dir.resolve("ratchet.properties"))).contains("line.coverage.percent=91.25");
    }

    @Test
    void aDropWithinTheToleranceAndAFirstRunPass() throws Exception {
        floor("90.03");
        assertThat(ratchet(report(9000, 1000)).exit()).as("90.00 vs 90.03").isZero();
        Files.delete(dir.resolve("ratchet.properties"));
        assertThat(ratchet(report(1, 1)).exit()).as("no floor yet").isZero();
        assertThat(Files.readString(dir.resolve("ratchet.properties"))).contains("=50.00");
    }

    @Test
    void onlyTheReportTotalCountsAndAMissingReportIsAnError() throws Exception {
        floor("90.00");
        String xml = "<report name=\"x\"><package name=\"p\"><counter type=\"LINE\" missed=\"90\" covered=\"10\"/></package>"
                + "<counter type=\"INSTRUCTION\" missed=\"1\" covered=\"9\"/><counter type=\"LINE\" missed=\"5\" covered=\"95\"/>"
                + "<counter type=\"METHOD\" missed=\"0\" covered=\"3\"/></report>";
        Path report = dir.resolve("jacoco.xml");
        Files.writeString(report, xml, StandardCharsets.UTF_8);
        assertThat(ratchet(report).exit()).as("95 %, not the package's 10 %").isZero();
        assertThat(ratchet(dir.resolve("missing.xml")).exit()).isEqualTo(2);
    }

    @Test
    void theModulesDomainAndApplicationCodeMustStayAtEightyPercent() throws Exception {
        floor("1.00");
        assertThat(ratchet(reportWithCore(79, 21, 0, 1000)).exit()).as("79 % of the core").isEqualTo(1);
        assertThat(ratchet(reportWithCore(79, 21, 0, 1000)).output())
                .contains("GR-06: domain + application line coverage is 79.00 %, below 80 %");
        GitRepo.Result ok = ratchet(reportWithCore(80, 20, 0, 1000));
        assertThat(ok.exit()).as("80 %").isZero();
        assertThat(ok.output()).contains("GR-06 domain + application 80.00 % (minimum 80 %)");
    }

    @Test
    void onlyTheModulesDomainAndApplicationPackagesCountForTheCore() throws Exception {
        floor("1.00");
        assertThat(ratchet(reportWithCore(9, 1, 1000, 0)).exit())
                .as("90 % core; the legacy and adapter packages at 0 % don't count").isZero();
    }

    private Path reportWithCore(int coreCovered, int coreMissed, int otherCovered, int otherMissed) throws Exception {
        Path report = dir.resolve("jacoco.xml");
        int covered = coreCovered + otherCovered;
        int missed = coreMissed + otherMissed;
        Files.writeString(report, "<?xml version=\"1.0\"?><report name=\"app\">"
                + "<package name=\"com/legacytonew/bugzooky/bugs/domain\"><class name=\"x\"><counter type=\"LINE\" missed=\"0\" covered=\"0\"/></class>"
                + "<counter type=\"LINE\" missed=\"" + coreMissed + "\" covered=\"" + coreCovered + "\"/></package>"
                + "<package name=\"com/legacytonew/bugzooky/bugs/application/port\"><counter type=\"LINE\" missed=\"0\" covered=\"0\"/></package>"
                + "<package name=\"com/legacytonew/bugzooky/bugs/adapter\"><counter type=\"LINE\" missed=\"" + otherMissed + "\" covered=\"0\"/></package>"
                + "<package name=\"net/sourceforge/stripes/examples/bugzooky\"><counter type=\"LINE\" missed=\"0\" covered=\"" + otherCovered + "\"/></package>"
                + "<counter type=\"LINE\" missed=\"" + missed + "\" covered=\"" + covered + "\"/></report>", StandardCharsets.UTF_8);
        return report;
    }

    private void floor(String percent) throws Exception {
        Files.writeString(dir.resolve("ratchet.properties"), "line.coverage.percent=" + percent + "\n");
    }

    private Path report(int covered, int missed) throws Exception {
        Path report = dir.resolve("jacoco.xml");
        Files.writeString(report, "<?xml version=\"1.0\"?><report name=\"app\"><package name=\"a\">"
                + "<counter type=\"LINE\" missed=\"1\" covered=\"1\"/></package>"
                + "<counter type=\"INSTRUCTION\" missed=\"3\" covered=\"7\"/><counter type=\"BRANCH\" missed=\"1\" covered=\"1\"/>"
                + "<counter type=\"LINE\" missed=\"" + missed + "\" covered=\"" + covered + "\"/>"
                + "<counter type=\"COMPLEXITY\" missed=\"1\" covered=\"1\"/></report>", StandardCharsets.UTF_8);
        return report;
    }

    private GitRepo.Result ratchet(Path report) throws Exception {
        Process p = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"),
                Path.of("scripts", "CoverageRatchet.java").toAbsolutePath().toString(), report.toString(),
                dir.resolve("ratchet.properties").toString()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new GitRepo.Result(p.waitFor(), out);
    }
}
