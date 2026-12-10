import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Guardrail GR-11: a commit that touches {@code src/} or {@code frontend/} also touches
 * {@code docs/devlog.md}, so every code change has its devlog entry.
 *
 * <pre>
 *   java scripts/CheckDevlog.java                 # the last commit
 *   java scripts/CheckDevlog.java main HEAD       # every commit in main..HEAD (CI)
 *   java scripts/CheckDevlog.java --staged        # what is staged now (pre-commit)
 * </pre>
 *
 * Exit 0 when every commit passes, 1 when one doesn't, 2 on a usage or git error.
 */
public class CheckDevlog {

    static final String DEVLOG = "docs/devlog.md";

    public static void main(String[] args) throws Exception {
        List<String> failures = new ArrayList<>();
        if (args.length == 1 && args[0].equals("--staged")) {
            check("the staged changes", git("diff", "--cached", "--name-only"), failures);
        } else if (args.length <= 2) {
            String base = args.length > 0 ? args[0] : "HEAD~1";
            String head = args.length > 1 ? args[1] : "HEAD";
            for (String commit : git("rev-list", "--reverse", "--no-merges", base + ".." + head).lines().toList()) {
                check("commit " + commit.substring(0, 7),
                        git("diff-tree", "--no-commit-id", "--name-only", "-r", "--root", commit), failures);
            }
        } else {
            System.err.println("Usage: java scripts/CheckDevlog.java [<base> [<head>]] | --staged");
            System.exit(2);
        }
        if (failures.isEmpty()) {
            System.out.println("GR-11 OK");
            return;
        }
        failures.forEach(f -> System.err.println("GR-11: " + f));
        System.exit(1);
    }

    static void check(String what, String names, List<String> failures) {
        List<String> paths = names.lines().map(String::strip).filter(l -> !l.isEmpty()).toList();
        boolean code = paths.stream().anyMatch(p -> p.startsWith("src/") || p.startsWith("frontend/"));
        if (code && !paths.contains(DEVLOG)) {
            failures.add(what + " changes code but not " + DEVLOG + ": add the slice's devlog entry");
        }
    }

    static String git(String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        Process p = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) {
            System.err.println(String.join(" ", command) + " failed");
            System.exit(2);
        }
        return out;
    }
}
