package com.legacytonew.bugzooky.guardrails;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** A throwaway git repository for testing the guardrail scripts in {@code scripts/}. */
final class GitRepo {

    record Result(int exit, String output) { }

    private final Path dir;

    GitRepo(Path dir) throws Exception {
        this.dir = dir;
        git("init", "-q");
        git("config", "user.email", "test@example.invalid");
        git("config", "user.name", "Test");
        git("config", "commit.gpgsign", "false");
        git("config", "core.hooksPath", "no-hooks");
    }

    Path dir() { return dir; }

    void write(String path, String content) throws IOException {
        Path file = dir.resolve(path);
        Files.createDirectories(file.getParent() == null ? dir : file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }

    void delete(String path) throws IOException {
        Files.delete(dir.resolve(path));
    }

    void commit(String message) throws Exception {
        git("add", "-A");
        git("commit", "-q", "--no-verify", "-m", message);
    }

    /** Runs {@code java scripts/<script>} from the real repository, inside this one. */
    Result run(String script, String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of(java(),
                Path.of("scripts", script).toAbsolutePath().toString()));
        command.addAll(List.of(args));
        Process p = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Result(p.waitFor(), out);
    }

    String git(String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        Process p = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) {
            throw new IllegalStateException(command + ": " + out);
        }
        return out;
    }

    private static String java() {
        return ProcessHandle.current().info().command().orElse("java");
    }
}
