import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Guardrail GR-10: the subject is {@code W<n>.S<n>: …} (or {@code W<n>: …} for a wave merge), and no
 * line credits an AI, an assistant or a co-author.
 *
 * <pre>
 *   java scripts/CheckCommitMessage.java .git/COMMIT_EDITMSG      # the commit-msg hook
 *   java scripts/CheckCommitMessage.java --range main HEAD        # every commit in main..HEAD (CI)
 * </pre>
 *
 * Exit 0 when every message passes, 1 when one doesn't, 2 on a usage or git error.
 */
public class CheckCommitMessage {

    static final Pattern SUBJECT = Pattern.compile("^W\\d+(\\.S\\d+)?: \\S.{0,98}$");
    static final List<Pattern> ATTRIBUTION = List.of(
            Pattern.compile("(?i)co-authored-by"),
            Pattern.compile("(?i)generated (with|by)"),
            Pattern.compile("(?i)(created|written|authored) (with|by) (an? )?(ai|assistant|model)"),
            Pattern.compile("(?i)\\b(claude|anthropic|chatgpt|openai|copilot|gemini)\\b"),
            Pattern.compile("(?i)\\bai[- ](assistant|generated|agent)\\b"),
            Pattern.compile("\\x{1F916}"));

    public static void main(String[] args) throws Exception {
        List<String> problems = new ArrayList<>();
        if (args.length == 1) {
            problems.addAll(check(Files.readString(Path.of(args[0]), StandardCharsets.UTF_8)));
        } else if (args.length == 3 && args[0].equals("--range")) {
            for (String commit : git("rev-list", "--reverse", "--no-merges", args[1] + ".." + args[2]).lines().toList()) {
                for (String p : check(git("log", "-1", "--format=%B", commit))) {
                    problems.add(commit.substring(0, 7) + ": " + p);
                }
            }
        } else {
            System.err.println("Usage: java scripts/CheckCommitMessage.java <message-file> | --range <base> <head>");
            System.exit(2);
        }
        if (problems.isEmpty()) {
            System.out.println("GR-10 OK");
            return;
        }
        problems.forEach(p -> System.err.println("GR-10: " + p));
        System.exit(1);
    }

    /** Problems with one message; comment lines (git's "# Please enter…") are ignored. */
    static List<String> check(String message) {
        List<String> lines = message.lines().filter(l -> !l.startsWith("#")).toList();
        List<String> problems = new ArrayList<>();
        String subject = lines.stream().filter(l -> !l.isBlank()).findFirst().orElse("");
        if (!SUBJECT.matcher(subject).matches()) {
            problems.add("subject must look like \"W1.S12: Add build guardrails\" (at most 100 characters): \""
                    + subject + "\"");
        }
        for (String line : lines) {
            for (Pattern p : ATTRIBUTION) {
                if (p.matcher(line).find()) {
                    problems.add("no attribution or AI credit in commit messages: \"" + line.strip() + "\"");
                    break;
                }
            }
        }
        return problems;
    }

    static String git(String... args) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        Process p = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) {
            System.err.println(String.join(" ", command).toLowerCase(Locale.ROOT) + " failed");
            System.exit(2);
        }
        return out;
    }
}
