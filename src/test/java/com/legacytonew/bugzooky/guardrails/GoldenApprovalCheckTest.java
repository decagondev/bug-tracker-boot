package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * GR-04 ({@code scripts/CheckGoldenApproval.java}) on a throwaway git repository: changing a golden
 * file or a characterization test needs a deviation-ledger change in the same commit.
 */
class GoldenApprovalCheckTest {

    private static final String MATRIX = "# Matrix\n\n## Behaviour inventory\n\n| BHV-001 | x |\n\n## Deviation ledger\n\n"
            + "| ID | Behaviours |\n|---|---|\n";

    @TempDir
    Path dir;

    private GitRepo repo;

    @BeforeEach
    void initRepository() throws Exception {
        repo = new GitRepo(dir);
        write("docs/parity-matrix.md", MATRIX);
        write("src/test/resources/golden/http/BHV-001-page.json", "{\"status\": 200}\n");
        write("src/test/java/x/DateCharacterizationTest.java", "class DateCharacterizationTest {}\n");
        commit("W0.S1: start");
    }

    @Test
    void aGoldenChangeWithoutALedgerChangeFails() throws Exception {
        write("src/test/resources/golden/http/BHV-001-page.json", "{\"status\": 500}\n");
        commit("W1.S1: change a golden file");
        GitRepo.Result r = check();
        assertThat(r.exit()).isEqualTo(1);
        assertThat(r.output()).contains("M src/test/resources/golden/http/BHV-001-page.json", "deviation ledger");
    }

    @Test
    void aGoldenChangeWithALedgerChangePasses() throws Exception {
        write("src/test/resources/golden/http/BHV-001-page.json", "{\"status\": 500}\n");
        write("docs/parity-matrix.md", MATRIX + "| DEV-001 | BHV-001 |\n");
        commit("W1.S1: change a golden file with a deviation");
        assertThat(check().exit()).isZero();
    }

    @Test
    void aChangeOutsideTheLedgerDoesNotCount() throws Exception {
        write("src/test/resources/golden/http/BHV-001-page.json", "{\"status\": 500}\n");
        write("docs/parity-matrix.md", MATRIX.replace("| BHV-001 | x |", "| BHV-001 | y |"));
        commit("W1.S1: edit the inventory, not the ledger");
        assertThat(check().exit()).isEqualTo(1);
    }

    @Test
    void addingAGoldenFilePasses() throws Exception {
        write("src/test/resources/golden/http/BHV-002-new.json", "{\"status\": 200}\n");
        commit("W1.S1: record a new golden file");
        assertThat(check().exit()).isZero();
    }

    @Test
    void deletingAGoldenFileOrChangingACharacterizationTestFails() throws Exception {
        repo.delete("src/test/resources/golden/http/BHV-001-page.json");
        commit("W1.S1: delete a golden file");
        assertThat(check().exit()).isEqualTo(1);
        write("src/test/java/x/DateCharacterizationTest.java", "class DateCharacterizationTest { int changed; }\n");
        commit("W1.S2: change a characterization test");
        GitRepo.Result r = check();
        assertThat(r.exit()).isEqualTo(1);
        assertThat(r.output()).contains("DateCharacterizationTest.java");
    }

    @Test
    void aRangeChecksEveryCommitAndStagedChangesAreChecked() throws Exception {
        String start = git("rev-parse", "HEAD").strip();
        write("src/test/resources/golden/http/BHV-001-page.json", "{\"status\": 500}\n");
        commit("W1.S1: unapproved change");
        write("docs/parity-matrix.md", MATRIX + "| DEV-001 | BHV-001 |\n");
        commit("W1.S2: ledger afterwards is too late");
        assertThat(check(start, "HEAD").exit()).as("range").isEqualTo(1);

        write("src/test/resources/golden/http/BHV-001-page.json", "{\"status\": 404}\n");
        git("add", "-A");
        assertThat(check("--staged").exit()).as("staged").isEqualTo(1);
    }

    private GitRepo.Result check(String... args) throws Exception {
        return repo.run("CheckGoldenApproval.java", args);
    }

    private void write(String path, String content) throws Exception {
        repo.write(path, content);
    }

    private void commit(String message) throws Exception {
        repo.commit(message);
    }

    private String git(String... args) throws Exception {
        return repo.git(args);
    }
}
