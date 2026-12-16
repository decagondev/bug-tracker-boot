package com.legacytonew.bugzooky.parity.differential;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.legacytonew.bugzooky.parity.driver.rest.RestApiDriver;
import com.legacytonew.bugzooky.parity.runner.Verdict;
import com.legacytonew.bugzooky.parity.runner.ParityRunner;
import com.legacytonew.bugzooky.parity.runner.ScenarioResult;
import com.legacytonew.bugzooky.parity.scenario.Scenario;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalogs;
import com.legacytonew.bugzooky.support.WebClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * The differential run of the two back ends (W17.S3, ADR-021): every scenario the REST driver runs, once against
 * the Java back end and once against the Hono one, each from the seed, with every answer recorded and compared
 * request by request ({@link AnswerDiff}). Start both with their test hook, then run this with
 * {@code -Ddifferential.java=http://127.0.0.1:18181/examples -Ddifferential.hono=http://127.0.0.1:8790/examples}.
 * The report goes to {@code target/parity/java-hono.md}; the run fails on a difference nobody explained, and on an
 * explanation for a scenario that no longer differs. {@code -Dparity.only=<regex>} runs only the matching
 * scenarios.
 */
@EnabledIfSystemProperty(named = "differential.hono", matches = "https?://.+")
class JavaHonoDifferentialTest {

    private static final String APP_ADDRESSES = "the app's page is text/html from the jar and text/html; charset=utf-8 "
            + "from Cloudflare's asset server, which serves the Worker's files (W17.S4); the page names its charset itself";

    /** Scenarios whose answers differ on purpose, and why. Kept exact: a listed one that doesn't differ fails the run. */
    static final Map<String, String> EXPLAINED = Map.of(
            "BHV-048 A page's address, and the original's, lead to the app's screen for it", APP_ADDRESSES,
            "BHV-048 The old logout and attachment addresses lead somewhere useful, and a link logs nobody out",
            APP_ADDRESSES);

    private record Run(ScenarioResult result, List<Answer> answers) {
    }

    @Test
    void everyAnswerOfHonoIsJavasOrTheDifferenceIsExplained() throws IOException {
        URI java = root("differential.java");
        URI hono = root("differential.hono");
        RestApiDriver onJava = new RestApiDriver(java, true);
        RestApiDriver onHono = new RestApiDriver(hono, true);

        Map<String, List<String>> differing = new LinkedHashMap<>();
        Set<String> explainedSeen = new HashSet<>();
        int compared = 0;
        int answers = 0;
        for (Scenario<?> scenario : ScenarioCatalogs.all()) {
            if (!selected(scenario)) {
                continue;
            }
            Run a = run(scenario, onJava, java.getPath());
            if (a.result().verdict() == Verdict.NOT_APPLICABLE) {
                continue;
            }
            Run b = run(scenario, onHono, hono.getPath());
            compared++;
            answers += a.answers().size();
            List<String> differences = new ArrayList<>();
            if (a.result().verdict() != b.result().verdict()) {
                differences.add("the scenario " + a.result().verdict() + " on Java, " + b.result().verdict() + " on Hono"
                        + (b.result().detail() == null ? "" : ": " + b.result().detail().lines().findFirst().orElse("")));
            }
            differences.addAll(AnswerDiff.between(a.answers(), b.answers()));
            if (!differences.isEmpty()) {
                differing.put(scenario.name(), differences);
            }
            if (EXPLAINED.containsKey(scenario.name())) {
                explainedSeen.add(scenario.name());
            }
        }

        List<String> unexplained = differing.keySet().stream().filter(name -> !EXPLAINED.containsKey(name)).toList();
        List<String> stale = EXPLAINED.keySet().stream()
                .filter(name -> explainedSeen.contains(name) && !differing.containsKey(name)).sorted().toList();
        Path report = Path.of("target", "parity", "java-hono.md");
        Files.createDirectories(report.getParent());
        Files.writeString(report, markdown(java, hono, compared, answers, differing));

        assertThat(compared).as("scenarios compared").isPositive();
        assertThat(unexplained).as("scenarios whose answers differ, unexplained: see " + report).isEmpty();
        assertThat(stale).as("explained scenarios that no longer differ").isEmpty();
        if (System.getProperty("parity.only") == null) {
            assertThat(EXPLAINED.keySet()).as("explained scenarios that didn't run").isSubsetOf(explainedSeen);
        }
    }

    private static Run run(Scenario<?> scenario, RestApiDriver driver, String contextPath) {
        List<Answer> answers = new ArrayList<>();
        WebClient.recordAnswers(page -> answers.add(Answer.of(page, contextPath)));
        try {
            return new Run(ParityRunner.run(scenario, driver), answers);
        } finally {
            WebClient.stopRecording();
        }
    }

    private static String markdown(URI java, URI hono, int compared, int answers, Map<String, List<String>> differing) {
        StringBuilder md = new StringBuilder("# The Java and Hono back ends, answer by answer\n\n");
        md.append("Java at ").append(java).append(", Hono at ").append(hono).append(": ").append(compared)
                .append(" scenarios, ").append(answers).append(" answers compared; ").append(differing.size())
                .append(" scenarios differ.\n");
        differing.forEach((name, differences) -> {
            md.append("\n## ").append(name).append("\n\n");
            String why = EXPLAINED.get(name);
            md.append(why == null ? "**Unexplained.**\n\n" : "Explained: " + why + "\n\n");
            differences.forEach(d -> md.append("- ").append(d.replace("\n", " ")).append('\n'));
        });
        return md.toString();
    }

    private static URI root(String property) {
        String value = System.getProperty(property);
        assertThat(value).as("-D" + property + " names the back end's /examples address").matches("https?://.+");
        return URI.create(value.replaceAll("/+$", ""));
    }

    private static boolean selected(Scenario<?> scenario) {
        String only = System.getProperty("parity.only");
        if (only == null) {
            return true;
        }
        Pattern p = Pattern.compile(only);
        return p.matcher(scenario.name()).find() || scenario.behaviours().stream().anyMatch(b -> p.matcher(b).find());
    }
}
