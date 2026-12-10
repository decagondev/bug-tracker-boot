import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Guardrail GR-06: line coverage never decreases. Reads the report-level LINE counter from JaCoCo's
 * XML report and compares it with the recorded floor; when coverage rose, the floor is raised so the
 * new level is kept (commit the updated file with the slice). Since the Wave 2 gate it also requires
 * the modules' domain and application packages ({@code com/legacytonew/bugzooky/<module>/domain} and
 * {@code …/application}, not their ports) to stay at {@value #CORE_MINIMUM} % or more.
 *
 * <pre>
 *   java scripts/CoverageRatchet.java target/site/jacoco/jacoco.xml quality/coverage-ratchet.properties
 * </pre>
 *
 * Exit 0 when coverage is at or above the floor (minus a 0.05-point tolerance for timing-dependent
 * lines), 1 when it dropped, 2 on a missing or unreadable report.
 */
public class CoverageRatchet {

    static final double TOLERANCE = 0.05;
    static final int CORE_MINIMUM = 80;
    private static final Pattern PACKAGE = Pattern.compile("<package name=\"([^\"]+)\">(.*?)</package>", Pattern.DOTALL);
    private static final Pattern PACKAGE_LINE = Pattern.compile(
            "<counter type=\"LINE\" missed=\"(\\d+)\" covered=\"(\\d+)\"/>(?:\\s*<counter type=\"[A-Z]+\"[^>]*/>)*\\s*$");
    private static final Pattern CORE_PACKAGE = Pattern.compile("com/legacytonew/bugzooky/[a-z]+/(domain|application)");
    private static final Pattern REPORT_LINE = Pattern.compile(
            "<counter type=\"LINE\" missed=\"(\\d+)\" covered=\"(\\d+)\"/>\\s*(?:<counter type=\"[A-Z]+\"[^>]*/>\\s*)*</report>");

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("Usage: java scripts/CoverageRatchet.java <jacoco.xml> <ratchet.properties>");
            System.exit(2);
        }
        Path report = Path.of(args[0]);
        Path ratchet = Path.of(args[1]);
        if (!Files.exists(report)) {
            System.err.println("GR-06: no coverage report at " + report + " (run ./mvnw verify)");
            System.exit(2);
        }
        double actual = lineCoverage(Files.readString(report, StandardCharsets.UTF_8));
        Properties floor = new Properties();
        if (Files.exists(ratchet)) {
            try (var in = Files.newBufferedReader(ratchet, StandardCharsets.UTF_8)) {
                floor.load(in);
            }
        }
        double minimum = Double.parseDouble(floor.getProperty("line.coverage.percent", "0"));
        System.out.printf(Locale.ROOT, "GR-06 line coverage %.2f %% (floor %.2f %%)%n", actual, minimum);
        if (actual + TOLERANCE < minimum) {
            System.err.printf(Locale.ROOT, "GR-06: line coverage dropped from %.2f %% to %.2f %%. Add tests.%n",
                    minimum, actual);
            System.exit(1);
        }
        double core = coreLineCoverage(Files.readString(report, StandardCharsets.UTF_8));
        System.out.printf(Locale.ROOT, "GR-06 domain + application %.2f %% (minimum %d %%)%n", core, CORE_MINIMUM);
        if (core < CORE_MINIMUM) {
            System.err.printf(Locale.ROOT, "GR-06: domain + application line coverage is %.2f %%, below %d %%. Add tests.%n",
                    core, CORE_MINIMUM);
            System.exit(1);
        }
        double newFloor = Math.floor(actual * 100) / 100;
        if (newFloor > minimum) {
            String text = "# GR-06 coverage ratchet: raised automatically by scripts/CoverageRatchet.java on\n"
                    + "# ./mvnw verify, never lowered by hand. Commit it with the slice.\n"
                    + String.format(Locale.ROOT, "line.coverage.percent=%.2f\n", newFloor);
            Files.createDirectories(ratchet.toAbsolutePath().getParent());
            Files.writeString(ratchet, text, StandardCharsets.UTF_8);
            System.out.printf(Locale.ROOT, "GR-06 floor raised to %.2f %%%n", newFloor);
        }
    }

    /** Line coverage of the modules' domain and application packages together, in percent (100 if none). */
    static double coreLineCoverage(String xml) {
        long missed = 0;
        long covered = 0;
        Matcher pkg = PACKAGE.matcher(xml);
        while (pkg.find()) {
            if (!CORE_PACKAGE.matcher(pkg.group(1)).matches()) {
                continue;
            }
            Matcher line = PACKAGE_LINE.matcher(pkg.group(2));
            if (line.find()) {
                missed += Long.parseLong(line.group(1));
                covered += Long.parseLong(line.group(2));
            }
        }
        return covered + missed == 0 ? 100 : 100.0 * covered / (covered + missed);
    }

    /** The whole report's line coverage in percent (the LINE counter that closes the report). */
    static double lineCoverage(String xml) {
        Matcher m = REPORT_LINE.matcher(xml);
        if (!m.find()) {
            throw new UncheckedIOException(new IOException("No report-level LINE counter in the JaCoCo XML"));
        }
        long missed = Long.parseLong(m.group(1));
        long covered = Long.parseLong(m.group(2));
        return covered + missed == 0 ? 0 : 100.0 * covered / (covered + missed);
    }
}
