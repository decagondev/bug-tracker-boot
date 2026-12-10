import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Guardrail GR-09: no secrets in the repository. Scans text files with gitleaks-style rules (cloud and
 * service keys, private keys, tokens, and long high-entropy values assigned to secret-like names).
 * CI also runs gitleaks itself from W1.S13; this scanner needs nothing but the JDK, so the pre-commit
 * hook works on every machine.
 *
 * <pre>
 *   java scripts/ScanSecrets.java            # every tracked file
 *   java scripts/ScanSecrets.java --staged   # the staged content (pre-commit)
 * </pre>
 *
 * A finding that is not a secret is allowed with {@code secrets:allow} on its line, or a
 * {@code <path regex> <match regex>} line in {@code .secrets-allowlist}. Exit 0 when clean, 1 on a
 * finding, 2 on a usage or git error.
 */
public class ScanSecrets {

    record Rule(String name, Pattern pattern, boolean checkEntropy) { }

    record Finding(String path, int line, String rule, String match) { }

    static final List<Rule> RULES = List.of(
            new Rule("AWS access key id", Pattern.compile("\\b(?:AKIA|ASIA)[0-9A-Z]{16}\\b"), false),
            new Rule("private key", Pattern.compile("-----BEGIN (?:[A-Z]+ )*PRIVATE KEY-----"), false),
            new Rule("GitHub token", Pattern.compile("\\b(?:gh[pousr]_[A-Za-z0-9]{36,}|github_pat_[A-Za-z0-9_]{50,})"), false),
            new Rule("Slack token", Pattern.compile("\\bxox[abposr]-[A-Za-z0-9-]{10,}"), false),
            new Rule("Google API key", Pattern.compile("\\bAIza[0-9A-Za-z_-]{35}\\b"), false),
            new Rule("Stripe live key", Pattern.compile("\\b[rs]k_live_[0-9A-Za-z]{20,}"), false),
            new Rule("AI provider key", Pattern.compile("\\bsk-(?:ant-|proj-)?[A-Za-z0-9_-]{32,}"), false),
            new Rule("JSON web token", Pattern.compile("\\beyJ[A-Za-z0-9_-]{10,}\\.eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}"), false),
            new Rule("secret assignment", Pattern.compile(
                    "(?i)(?:password|passwd|pwd|secret|api[_-]?key|access[_-]?key|auth[_-]?token|client[_-]?secret)"
                            + "[\"']?\\s*[:=]\\s*[\"']?([A-Za-z0-9+/=_\\-!@#$%^&*.]{16,})"), true));

    static final String INLINE_ALLOW = "secrets:allow";

    public static void main(String[] args) throws Exception {
        boolean staged = args.length == 1 && args[0].equals("--staged");
        if (args.length > 1 || (args.length == 1 && !staged)) {
            System.err.println("Usage: java scripts/ScanSecrets.java [--staged]");
            System.exit(2);
        }
        List<String[]> allow = allowlist();
        List<Finding> findings = new ArrayList<>();
        String files = staged ? git("diff", "--cached", "--name-only", "--diff-filter=ACMR") : git("ls-files");
        for (String path : files.lines().filter(l -> !l.isBlank()).toList()) {
            byte[] bytes;
            if (staged) {
                bytes = gitBytes("show", ":" + path);
            } else {
                Path file = Path.of(path);
                if (!Files.isRegularFile(file)) {
                    continue;
                }
                bytes = Files.readAllBytes(file);
            }
            String text = text(bytes);
            if (text != null) {
                findings.addAll(scan(path, text, allow));
            }
        }
        if (findings.isEmpty()) {
            System.out.println("GR-09 OK: no secrets found");
            return;
        }
        for (Finding f : findings) {
            System.err.println("GR-09: " + f.path() + ":" + f.line() + " " + f.rule() + ": " + redact(f.match()));
        }
        System.exit(1);
    }

    /** Findings in one file's text, minus allowed ones. */
    static List<Finding> scan(String path, String text, List<String[]> allow) {
        List<Finding> out = new ArrayList<>();
        String[] lines = text.split("\\R", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.contains(INLINE_ALLOW)) {
                continue;
            }
            for (Rule rule : RULES) {
                Matcher m = rule.pattern().matcher(line);
                while (m.find()) {
                    String value = m.groupCount() > 0 && m.group(1) != null ? m.group(1) : m.group();
                    if (rule.checkEntropy() && !looksRandom(value)) {
                        continue;
                    }
                    if (allowed(path, value, allow)) {
                        continue;
                    }
                    out.add(new Finding(path, i + 1, rule.name(), value));
                }
            }
        }
        return out;
    }

    static boolean allowed(String path, String match, List<String[]> allow) {
        return allow.stream().anyMatch(a -> path.matches(a[0]) && Pattern.compile(a[1]).matcher(match).find());
    }

    /** A secret-like value: letters and digits mixed, and high entropy (not an identifier or a word). */
    static boolean looksRandom(String value) {
        return value.chars().anyMatch(Character::isDigit) && value.chars().anyMatch(Character::isLetter)
                && entropy(value) >= 3.5;
    }

    /** Shannon entropy in bits per character. */
    static double entropy(String s) {
        Map<Character, Integer> counts = new HashMap<>();
        for (char c : s.toCharArray()) {
            counts.merge(c, 1, Integer::sum);
        }
        double h = 0;
        for (int n : counts.values()) {
            double p = (double) n / s.length();
            h -= p * Math.log(p) / Math.log(2);
        }
        return h;
    }

    static List<String[]> allowlist() throws IOException {
        Path file = Path.of(".secrets-allowlist");
        List<String[]> out = new ArrayList<>();
        if (Files.exists(file)) {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String l = line.strip();
                if (!l.isEmpty() && !l.startsWith("#")) {
                    String[] parts = l.split("\\s+", 2);
                    out.add(new String[] {parts[0], parts.length > 1 ? parts[1] : ".*"});
                }
            }
        }
        return out;
    }

    /** UTF-8 text, or null for binary files. */
    static String text(byte[] bytes) {
        for (int i = 0; i < Math.min(bytes.length, 8000); i++) {
            if (bytes[i] == 0) {
                return null;
            }
        }
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return null;
        }
    }

    static String redact(String s) {
        return s.length() <= 8 ? "****" : s.substring(0, 4) + "..." + s.substring(s.length() - 2);
    }

    static String git(String... args) throws Exception {
        return new String(gitBytes(args), StandardCharsets.UTF_8);
    }

    static byte[] gitBytes(String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of("git", "-c", "core.quotepath=off"));
        command.addAll(List.of(args));
        Process p = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        byte[] out = p.getInputStream().readAllBytes();
        if (p.waitFor() != 0) {
            System.err.println(String.join(" ", command) + " failed");
            System.exit(2);
        }
        return out;
    }
}
