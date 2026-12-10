package com.legacytonew.bugzooky.parity.report;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.legacytonew.bugzooky.parity.runner.ScenarioResult;
import com.legacytonew.bugzooky.parity.runner.Verdict;

/** Writes {@code scorecard.json} (for CI and tools) and {@code scorecard.md} (for people). */
public final class ScorecardWriter {

    /** Where the build puts it; CI publishes this folder. */
    public static final Path DEFAULT_DIR = Path.of("target", "parity");

    private ScorecardWriter() {
    }

    public static void write(Scorecard scorecard, Path dir) {
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("scorecard.json"), json(scorecard), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("scorecard.md"), markdown(scorecard), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write the scorecard to " + dir.toAbsolutePath(), e);
        }
    }

    public static String json(Scorecard scorecard) {
        try {
            return new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT).writeValueAsString(scorecard) + "\n";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String markdown(Scorecard s) {
        StringBuilder md = new StringBuilder();
        md.append("# Parity scorecard\n\n");
        md.append("Generated ").append(s.generatedAt()).append(" from `docs/parity-matrix.md` and the scenario catalogue.\n\n");
        md.append("✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable\n\n");

        md.append("## Summary\n\n");
        if (s.drivers().isEmpty()) {
            md.append("No drivers are active yet, so every behaviour is ⬜ not covered.\n\n");
        } else {
            md.append("| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |\n|---|---|---|---|---|---|---|---|\n");
            for (Scorecard.DriverSummary d : s.summaries()) {
                md.append("| ").append(d.driver()).append(" | ").append(percent(d.score())).append(" | ")
                        .append(d.passed()).append(" | ").append(d.failed()).append(" | ").append(d.deviations())
                        .append(" | ").append(d.notCovered()).append(" | ").append(d.notApplicable()).append(" | ")
                        .append(d.scenariosRun()).append(" / ")
                        .append(d.scenariosTotal()).append(" |\n");
            }
            md.append('\n');
            for (Scorecard.DriverInfo d : s.drivers()) {
                md.append("- **").append(d.name()).append("**: ").append(escape(d.description())).append('\n');
            }
            md.append('\n');
        }
        md.append(s.behaviours().size()).append(" behaviours, ").append(s.scenarios().stream().map(ScenarioResult::scenario)
                .distinct().count()).append(" scenarios run.\n\n");

        if (!s.problems().isEmpty()) {
            md.append("## Catalogue problems\n\n");
            s.problems().forEach(p -> md.append("- ").append(escape(p)).append('\n'));
            md.append('\n');
        }

        md.append("## Behaviours\n\n| Behaviour | Area | Policy |");
        s.drivers().forEach(d -> md.append(' ').append(d.name()).append(" |"));
        md.append(" Scenarios |\n|---|---|---|");
        s.drivers().forEach(d -> md.append("---|"));
        md.append("---|\n");
        for (Scorecard.BehaviourRow b : s.behaviours()) {
            md.append("| ").append(b.id()).append(" | ").append(escape(b.area())).append(" | ").append(escape(b.policy())).append(" |");
            s.drivers().forEach(d -> md.append(' ').append(b.cells().get(d.name()).symbol()).append(" |"));
            md.append(' ').append(b.scenarios().size()).append(" |\n");
        }
        md.append('\n');

        List<ScenarioResult> failed = s.scenarios().stream().filter(r -> r.verdict() == Verdict.FAIL).collect(Collectors.toList());
        if (!failed.isEmpty()) {
            md.append("## Failures\n\n");
            for (ScenarioResult r : failed) {
                md.append("### ").append(escape(r.scenario())).append(" [").append(r.driver()).append("]\n\n```text\n")
                        .append(r.detail()).append("\n```\n\n");
            }
        }

        List<ScenarioResult> deviating = s.scenarios().stream().filter(r -> r.deviation() != null).collect(Collectors.toList());
        if (!deviating.isEmpty()) {
            md.append("## Deviations implemented (these differ from baseline/wave-0 on purpose)\n\n");
            deviating.forEach(r -> md.append("- ").append(r.deviation()).append(": ").append(escape(r.scenario()))
                    .append(" [").append(r.driver()).append("] ").append(r.verdict() == Verdict.PASS ? "✅" : r.verdict() == Verdict.FAIL ? "❌" : "⬜")
                    .append('\n'));
            md.append('\n');
        }

        List<ScenarioResult> defects = s.scenarios().stream().filter(r -> r.knownLegacyDefect() != null).collect(Collectors.toList());
        if (!defects.isEmpty()) {
            md.append("## Known legacy defects asserted as-is\n\n");
            defects.forEach(r -> md.append("- ").append(r.knownLegacyDefect()).append(": ").append(escape(r.scenario()))
                    .append(" [").append(r.driver()).append("] ").append(r.verdict() == Verdict.PASS ? "✅" : r.verdict() == Verdict.FAIL ? "❌" : "⬜")
                    .append('\n'));
            md.append('\n');
        }
        return md.toString();
    }

    private static String percent(Double score) {
        return score == null ? "n/a" : String.format(Locale.ROOT, "%.1f %%", score * 100);
    }

    private static String escape(String text) {
        return text.replace("|", "\\|");
    }
}
