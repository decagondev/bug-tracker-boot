package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * GR-09 ({@code ScanSecrets}), GR-10 ({@code CheckCommitMessage}) and GR-11 ({@code CheckDevlog}) on a
 * throwaway repository, plus GR-09 and GR-10's rules on this repository itself.
 */
class CommitGuardrailsTest {

    // Built by concatenation so this file doesn't trip the scanner it tests.
    private static final String AWS_KEY = "AKIA" + "QX7RT2L9ZK4M8WPB";
    private static final String GITHUB_TOKEN = "ghp_" + "a1B2c3D4e5F6g7H8i9J0k1L2m3N4o5P6q7R8";
    private static final String PRIVATE_KEY = "-----BEGIN RSA " + "PRIVATE KEY-----";
    private static final String GENERIC = "api_key" + " = \"Zq81mT5vR0aXc7Lp2KwE9uB\"";

    @TempDir
    Path dir;

    private GitRepo repo;

    @BeforeEach
    void init() throws Exception {
        repo = new GitRepo(dir);
        repo.write("docs/devlog.md", "# Devlog\n");
        repo.write("src/main/App.java", "class App {}\n");
        repo.commit("W0.S1: start");
    }

    @Test
    void secretsAreFoundInTrackedAndStagedFiles() throws Exception {
        repo.write("config/app.properties", "aws.key=" + AWS_KEY + "\n" + GENERIC + "\n");
        repo.write("notes.md", "token " + GITHUB_TOKEN + "\n" + PRIVATE_KEY + "\n");
        repo.commit("W1.S1: oops");
        GitRepo.Result all = repo.run("ScanSecrets.java");
        assertThat(all.exit()).isEqualTo(1);
        assertThat(all.output()).contains("config/app.properties:1 AWS access key id", "config/app.properties:2 secret assignment",
                "notes.md:1 GitHub token", "notes.md:2 private key").doesNotContain(AWS_KEY, GITHUB_TOKEN);

        repo.write("staged.txt", "key " + AWS_KEY + "\n");
        repo.git("add", "staged.txt");
        assertThat(repo.run("ScanSecrets.java", "--staged").output()).contains("staged.txt:1").doesNotContain("notes.md");
    }

    @Test
    void ordinaryCodeAndAllowedValuesPass() throws Exception {
        repo.write("src/main/Login.java", "this.acceptsAnyPassword = acceptsAnyPassword;\npassword = \"scooby\";\n"
                + "String secret = \"" + "Zq81mT5vR0aXc7Lp2KwE9uB" + "\"; // secrets:allow test fixture\n");
        repo.write("src/test/Fixture.java", "String k = \"" + AWS_KEY + "\";\n");
        repo.write(".secrets-allowlist", "# test fixtures\nsrc/test/.* AKIA\n");
        repo.write("image.bin", "\0\0" + AWS_KEY);
        repo.commit("W1.S1: code");
        GitRepo.Result r = repo.run("ScanSecrets.java");
        assertThat(r.exit()).as(r.output()).isZero();
    }

    @Test
    void thisRepositoryHasNoSecrets() throws Exception {
        Process p = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"), "scripts/ScanSecrets.java")
                .redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes());
        assertThat(p.waitFor()).as(out).isZero();
    }

    @Test
    void commitSubjectsFollowTheSliceConvention() throws Exception {
        assertThat(message("W1.S12: Add build guardrails\n\nBody.\n").exit()).isZero();
        assertThat(message("W2: Merge wave 2\n").exit()).isZero();
        assertThat(message("# comment first\nW3.S1: Strangler routing\n").exit()).isZero();
        assertThat(message("Add build guardrails\n").output()).contains("subject must look like");
        assertThat(message("W1.S12 Add build guardrails\n").exit()).isEqualTo(1);
        assertThat(message("W1.S12: " + "x".repeat(100) + "\n").exit()).isEqualTo(1);
    }

    @Test
    void attributionIsRejected() throws Exception {
        for (String line : new String[] {"Co-Authored-By: Someone <a@b.c>", "\uD83E\uDD16 Generated with a tool",
                "Written by an AI assistant", "Helped by Claude", "Made with ChatGPT"}) {
            GitRepo.Result r = message("W1.S12: Add guardrails\n\n" + line + "\n");
            assertThat(r.exit()).as(line).isEqualTo(1);
            assertThat(r.output()).contains("no attribution");
        }
        assertThat(message("W1.S12: Name fields after Stripes' generated field names\n").exit())
                .as("\"generated\" alone is fine").isZero();
    }

    @Test
    void aRangeChecksEveryCommitMessage() throws Exception {
        String start = repo.git("rev-parse", "HEAD").strip();
        repo.write("a.txt", "a");
        repo.commit("W1.S1: fine");
        repo.write("b.txt", "b");
        repo.commit("not fine");
        GitRepo.Result r = repo.run("CheckCommitMessage.java", "--range", start, "HEAD");
        assertThat(r.exit()).isEqualTo(1);
        assertThat(r.output()).contains("\"not fine\"").doesNotContain("W1.S1: fine\"");
    }

    @Test
    void codeChangesNeedADevlogEntry() throws Exception {
        String start = repo.git("rev-parse", "HEAD").strip();
        repo.write("src/main/App.java", "class App { int x; }\n");
        repo.commit("W1.S1: code without devlog");
        assertThat(repo.run("CheckDevlog.java").output()).contains("changes code but not docs/devlog.md");

        repo.write("src/main/App.java", "class App { int y; }\n");
        repo.write("docs/devlog.md", "# Devlog\n\n### entry\n");
        repo.commit("W1.S2: code with devlog");
        assertThat(repo.run("CheckDevlog.java").exit()).isZero();

        repo.write("README.md", "docs only\n");
        repo.commit("W1.S3: docs only");
        assertThat(repo.run("CheckDevlog.java").exit()).isZero();
        assertThat(repo.run("CheckDevlog.java", start, "HEAD").exit()).as("the range includes W1.S1").isEqualTo(1);

        repo.write("frontend/src/main.tsx", "x\n");
        repo.git("add", "-A");
        assertThat(repo.run("CheckDevlog.java", "--staged").exit()).isEqualTo(1);
    }

    private GitRepo.Result message(String text) throws Exception {
        repo.write("MSG", text);
        return repo.run("CheckCommitMessage.java", repo.dir().resolve("MSG").toString());
    }
}
