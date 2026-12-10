import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Guardrail GR-04: a commit that changes golden files or characterization tests must change the
 * deviation ledger too, so parity is never "fixed" silently.
 *
 * <pre>
 *   java scripts/CheckGoldenApproval.java                 # the last commit (HEAD~1..HEAD)
 *   java scripts/CheckGoldenApproval.java main HEAD       # every commit in main..HEAD (CI)
 *   java scripts/CheckGoldenApproval.java --staged        # what is staged now (pre-commit)
 * </pre>
 *
 * Guarded: anything under {@code src/test/resources/golden/} and any {@code *CharacterizationTest.java},
 * when modified, deleted or renamed. Adding a file is recording, not changing, so it passes. The
 * ledger is the "## Deviation ledger" section of {@code docs/parity-matrix.md}. Exit 0 when every
 * commit passes, 1 when one doesn't, 2 on a usage or git error.
 */
public class CheckGoldenApproval {

    static final String MATRIX = "docs/parity-matrix.md";
    static final String LEDGER_HEADING = "## Deviation ledger";

    public static void main(String[] args) {
        try {
            List<String> failures = new ArrayList<>();
            if (args.length == 1 && args[0].equals("--staged")) {
                check("the staged changes", git("diff", "--cached", "--name-status", "-M"), "HEAD", "", failures);
            } else if (args.length <= 2) {
                String base = args.length > 0 ? args[0] : "HEAD~1";
                String head = args.length > 1 ? args[1] : "HEAD";
                for (String commit : git("rev-list", "--reverse", base + ".." + head).lines().toList()) {
                    String parents = git("rev-list", "--parents", "-n", "1", commit).strip();
                    if (!parents.contains(" ")) {
                        continue; // the root commit has nothing to compare with
                    }
                    check("commit " + commit.substring(0, 7),
                            git("diff", "--name-status", "-M", commit + "^", commit), commit + "^", commit, failures);
                }
            } else {
                System.err.println("Usage: java scripts/CheckGoldenApproval.java [<base> [<head>]] | --staged");
                System.exit(2);
            }
            if (failures.isEmpty()) {
                System.out.println("GR-04 OK: no golden or characterization change without a ledger change.");
                return;
            }
            failures.forEach(System.err::println);
            System.err.println("GR-04: record the change as a DEV-nnn row in the deviation ledger ("
                    + MATRIX + ") in the same commit.");
            System.exit(1);
        } catch (IllegalStateException | UncheckedIOException e) {
            System.err.println("GR-04 check failed to run: " + e.getMessage());
            System.exit(2);
        }
    }

    /** @param after a commit, or "" for the index */
    static void check(String what, String nameStatus, String before, String after, List<String> failures) {
        List<String> guarded = new ArrayList<>();
        for (String line : nameStatus.lines().toList()) {
            String[] parts = line.split("\t");
            if (parts.length < 2 || parts[0].startsWith("A")) {
                continue;
            }
            if (isGuarded(parts[1])) {
                guarded.add(parts[0].charAt(0) + " " + parts[1]);
            }
        }
        if (!guarded.isEmpty() && ledger(before).equals(ledger(after))) {
            failures.add(what + " changes " + String.join(", ", guarded) + " but not the deviation ledger");
        }
    }

    static boolean isGuarded(String path) {
        return path.startsWith("src/test/resources/golden/") || path.endsWith("CharacterizationTest.java");
    }

    /** The ledger section of the matrix at a revision ("" = the index), or "" when there is none. */
    static String ledger(String revision) {
        String matrix;
        try {
            matrix = git("show", revision + ":" + MATRIX);
        } catch (IllegalStateException e) {
            return "";
        }
        int start = matrix.indexOf(LEDGER_HEADING);
        if (start < 0) {
            return "";
        }
        int end = matrix.indexOf("\n## ", start + LEDGER_HEADING.length());
        return matrix.substring(start, end < 0 ? matrix.length() : end);
    }

    static String git(String... args) {
        List<String> command = new ArrayList<>(List.of("git", "-c", "core.quotepath=off"));
        command.addAll(List.of(args));
        try {
            Process p = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (p.waitFor() != 0) {
                throw new IllegalStateException(String.join(" ", command) + " exited " + p.exitValue());
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
