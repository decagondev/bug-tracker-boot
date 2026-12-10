import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Guardrail GR-03: every active driver scores 100 % (no failing scenario on a scorable behaviour), and
 * the number of behaviours each driver passes never drops. Reads {@code target/parity/scorecard.json}
 * (written by ParityTest) and the floor in {@code quality/parity-ratchet.properties}, which it raises
 * when a driver passes more (commit it with the slice).
 *
 * <pre>
 *   java scripts/CheckParity.java target/parity/scorecard.json quality/parity-ratchet.properties
 * </pre>
 *
 * Exit 0 when every driver passes, 1 when one doesn't, 2 on a missing or unreadable scorecard.
 */
public class CheckParity {

    private static final Pattern SUMMARY = Pattern.compile(
            "\"driver\"\\s*:\\s*\"([^\"]+)\"[^}]*?\"passed\"\\s*:\\s*(\\d+)[^}]*?\"failed\"\\s*:\\s*(\\d+)"
                    + "[^}]*?\"score\"\\s*:\\s*(null|[0-9.Ee+-]+)");

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("Usage: java scripts/CheckParity.java <scorecard.json> <ratchet.properties>");
            System.exit(2);
        }
        Path scorecard = Path.of(args[0]);
        Path ratchet = Path.of(args[1]);
        if (!Files.exists(scorecard)) {
            System.err.println("GR-03: no scorecard at " + scorecard + " (ParityTest writes it)");
            System.exit(2);
        }
        String json = Files.readString(scorecard, StandardCharsets.UTF_8);
        int summariesAt = json.indexOf("\"summaries\"");
        Matcher m = SUMMARY.matcher(summariesAt < 0 ? "" : json.substring(summariesAt));
        Map<String, Integer> passed = new TreeMap<>();
        List<String> failures = new ArrayList<>();
        while (m.find()) {
            String driver = m.group(1);
            passed.put(driver, Integer.parseInt(m.group(2)));
            int failed = Integer.parseInt(m.group(3));
            String score = m.group(4);
            if (failed > 0 || (!score.equals("null") && Double.parseDouble(score) < 1.0)) {
                failures.add(driver + " scores " + (score.equals("null") ? "n/a" : Math.round(Double.parseDouble(score) * 1000) / 10.0 + " %")
                        + " with " + failed + " failing behaviour(s); see target/parity/scorecard.md");
            }
        }
        if (passed.isEmpty()) {
            System.err.println("GR-03: no driver summaries in " + scorecard);
            System.exit(2);
        }
        Properties floor = new Properties();
        if (Files.exists(ratchet)) {
            try (var in = Files.newBufferedReader(ratchet, StandardCharsets.UTF_8)) {
                floor.load(in);
            }
        }
        boolean raise = false;
        for (String key : floor.stringPropertyNames()) {
            String driver = key.replaceFirst("\\.passed$", "");
            int minimum = Integer.parseInt(floor.getProperty(key).strip());
            Integer now = passed.get(driver);
            if (now == null) {
                failures.add(driver + " is in " + ratchet + " but didn't run (retiring a driver means editing that file)");
            } else if (now < minimum) {
                failures.add(driver + " passes " + now + " behaviours, fewer than the " + minimum + " it passed before");
            }
        }
        for (Map.Entry<String, Integer> e : passed.entrySet()) {
            String recorded = floor.getProperty(e.getKey() + ".passed");
            if (recorded == null || e.getValue() > Integer.parseInt(recorded.strip())) {
                raise = true;
            }
        }
        passed.forEach((d, n) -> System.out.println("GR-03 " + d + ": " + n + " behaviours pass"));
        if (!failures.isEmpty()) {
            failures.forEach(f -> System.err.println("GR-03: " + f));
            System.exit(1);
        }
        if (raise) {
            StringBuilder text = new StringBuilder("# GR-03 parity ratchet: behaviours each driver passes. Raised automatically by\n"
                    + "# scripts/CheckParity.java on ./mvnw verify, never lowered by hand. Commit it with the slice.\n");
            Map<String, Integer> merged = new TreeMap<>();
            floor.stringPropertyNames().forEach(k -> merged.put(k.replaceFirst("\\.passed$", ""), Integer.parseInt(floor.getProperty(k).strip())));
            passed.forEach((d, n) -> merged.merge(d, n, Math::max));
            merged.forEach((d, n) -> text.append(d).append(".passed=").append(n).append('\n'));
            Files.createDirectories(ratchet.toAbsolutePath().getParent());
            Files.writeString(ratchet, text.toString(), StandardCharsets.UTF_8);
            System.out.println("GR-03 floor raised: " + merged);
        }
    }
}
