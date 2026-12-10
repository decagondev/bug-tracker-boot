package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * GR-04 ({@code scripts/CheckGoldenApproval.java}) on a throwaway git repository: changing a golden
 * file or a characterization test needs a deviation-ledger change in the same commit.
 */
class GoldenApprovalCheckTest {

    private static final Path SCRIPT = Path.of("scripts", "CheckGoldenApproval.java").toAbsolutePath();
    private static final String MATRIX = "# Matrix\n\n## Behaviour inventory\n\n| BHV-001 | x |\n\n## Deviation ledger\n\n"
            + "| ID | Behaviours |\n|---|---|\n";

    @TempDir
    Path repo;

    @BeforeEach
    void initRepository() throws Exception {
        git("init", "-q");
        git("config", "user.email", "test@example.invalid");
        git("config", "user.name", "Test");
        git("config", "commit.gpgsign", "false");
        write("docs/parity-matrix.md", MATRIX);
        write("src/test/resources/golden/http/BHV-001-page.json", "{\"status\": 200}\n");
        write("src/test/java/x/DateCharacterizationTest.java", "class DateCharacterizationTest {}\n");
        commit("W0.S1: start");
    }

    @Test
    void aGoldenChangeWithoutALedgerChangeFails() throws Exception {
        write("src/test/resources/golden/http/BHV-001-page.json", "{\"status\": 500}\n");
        commit("W1.S1: change a golden file");
        Result r = check();
        assertThat(r.exit).isEqualTo(1);
        assertThat(r.output).contains("M src/test/resources/golden/http/BHV-001-page.json", "deviation ledger");
    }

    @Test
    void aGoldenChangeWithALedgerChangePasses() throws Exception {
        write("src/test/resources/golden/http/BHV-001-page.json", "{\"status\": 500}\n");
        write("docs/parity-matrix.md", MATRIX + "| DEV-001 | BHV-001 |\n");
        commit("W1.S1: change a golden file with a deviation");
        assertThat(check().exit).isZero();
    }

    @Test
    void aChangeOutsideTheLedgerDoesNotCount() throws Exception {
        write("src/test/resources/golden/http/BHV-001-page.json", "{\"status\": 500}\n");
        write("docs/parity-matrix.md", MATRIX.replace("| BHV-001 | x |", "| BHV-001 | y |"));
        commit("W1.S1: edit the inventory, not the ledger");
        assertThat(check().exit).isEqualTo(1);
    }

    @Test
    void addingAGoldenFilePasses() throws Exception {
        write("src/test/resources/golden/http/BHV-002-new.json", "{\"status\": 200}\n");
        commit("W1.S1: record a new golden file");
        assertThat(check().exit).isZero();
    }

    @Test
    void deletingAGoldenFileOrChangingACharacterizationTestFails() throws Exception {
        Files.delete(repo.resolve("src/test/resources/golden/http/BHV-001-page.json"));
        commit("W1.S1: delete a golden file");
        assertThat(check().exit).isEqualTo(1);
        write("src/test/java/x/DateCharacterizationTest.java", "class DateCharacterizationTest { int changed; }\n");
        commit("W1.S2: change a characterization test");
        Result r = check();
        assertThat(r.exit).isEqualTo(1);
        assertThat(r.output).contains("DateCharacterizationTest.java");
    }

    @Test
    void aRangeChecksEveryCommitAndStagedChangesAreChecked() throws Exception {
        String start = git("rev-parse", "HEAD").strip();
        write("src/test/resources/golden/http/BHV-001-page.json", "{\"status\": 500}\n");
        commit("W1.S1: unapproved change");
        write("docs/parity-matrix.md", MATRIX + "| DEV-001 | BHV-001 |\n");
        commit("W1.S2: ledger afterwards is too late");
        assertThat(check(start, "HEAD").exit).as("range").isEqualTo(1);

        write("src/test/resources/golden/http/BHV-001-page.json", "{\"status\": 404}\n");
        git("add", "-A");
        assertThat(check("--staged").exit).as("staged").isEqualTo(1);
    }

    private record Result(int exit, String output) { }

    private Result check(String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of(java(), SCRIPT.toString()));
        command.addAll(List.of(args));
        Process p = new ProcessBuilder(command).directory(repo.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Result(p.waitFor(), out);
    }

    private static String java() {
        return ProcessHandle.current().info().command().orElse("java");
    }

    private void write(String path, String content) throws IOException {
        Path file = repo.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }

    private void commit(String message) throws Exception {
        git("add", "-A");
        git("commit", "-q", "--no-verify", "-m", message);
    }

    private String git(String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        Process p = new ProcessBuilder(command).directory(repo.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) {
            throw new IllegalStateException(command + ": " + out);
        }
        return out;
    }
}
