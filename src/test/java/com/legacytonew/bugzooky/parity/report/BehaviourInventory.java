package com.legacytonew.bugzooky.parity.report;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The behaviour inventory and deviation ledger, read from {@code docs/parity-matrix.md}, the single
 * source of truth. The scorecard lists every behaviour, covered or not.
 */
public record BehaviourInventory(List<Behaviour> behaviours, List<Deviation> deviations) {

    public static final Path DEFAULT = Path.of("docs", "parity-matrix.md");

    private static final Pattern BHV_ROW = Pattern.compile("^\\| (BHV-\\d{3}) \\|");
    private static final Pattern DEV_ROW = Pattern.compile("^\\| (DEV-\\d{3}) \\|");
    private static final Pattern NUMBER = Pattern.compile("(?:BHV-)?(\\d{3})");

    /**
     * A row of the behaviour inventory.
     *
     * @param coverage the coverage columns as written in the matrix: Golden, HTML, API, SPA → "✅", "⬜", "➖"...
     */
    public record Behaviour(String id, String area, String description, String policy, Map<String, String> coverage) {

        public Behaviour(String id, String area, String description, String policy) {
            this(id, area, description, policy, Map.of());
        }

        /** False when the matrix marks the behaviour ➖ for that driver column. */
        public boolean appliesTo(String column) {
            return column == null || !"➖".equals(coverage.get(column));
        }
    }

    /**
     * A row of the deviation ledger. Status runs Proposed → Under review → Approved → Implemented, or Rejected.
     */
    public record Deviation(String id, List<String> behaviours, String change, String slice, String status) {

        /** Approved but not yet implemented: the behaviour is in flux, so it's left out of the score. */
        public boolean inFlux() {
            return "Approved".equalsIgnoreCase(status);
        }
    }

    public BehaviourInventory {
        behaviours = List.copyOf(behaviours);
        deviations = List.copyOf(deviations);
    }

    public static BehaviourInventory load() {
        return load(DEFAULT);
    }

    public static BehaviourInventory load(Path parityMatrix) {
        try {
            return parse(Files.readString(parityMatrix, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the parity matrix " + parityMatrix.toAbsolutePath(), e);
        }
    }

    public static BehaviourInventory parse(String markdown) {
        List<Behaviour> behaviours = new ArrayList<>();
        List<Deviation> deviations = new ArrayList<>();
        for (String line : markdown.split("\\R")) {
            if (BHV_ROW.matcher(line).find()) {
                List<String> c = cells(line);
                Map<String, String> coverage = c.size() >= 9
                        ? Map.of("Golden", c.get(5), "HTML", c.get(6), "API", c.get(7), "SPA", c.get(8)) : Map.of();
                behaviours.add(new Behaviour(c.get(0), c.get(1), c.get(2), c.get(3), coverage));
            } else if (DEV_ROW.matcher(line).find()) {
                List<String> c = cells(line);
                deviations.add(new Deviation(c.get(0), behaviourIds(c.get(1)), c.get(2), c.get(4), c.get(5)));
            }
        }
        return new BehaviourInventory(behaviours, deviations);
    }

    public Optional<Behaviour> behaviour(String id) {
        return behaviours.stream().filter(b -> b.id().equals(id)).findFirst();
    }

    /** Deviations that are approved but not implemented and touch this behaviour. */
    public List<Deviation> inFluxDeviations(String behaviourId) {
        return deviations.stream().filter(d -> d.inFlux() && d.behaviours().contains(behaviourId))
                .collect(Collectors.toList());
    }

    private static List<String> cells(String line) {
        String inner = line.strip();
        inner = inner.substring(1, inner.endsWith("|") ? inner.length() - 1 : inner.length());
        return Arrays.stream(inner.split("\\|", -1)).map(String::strip).collect(Collectors.toList());
    }

    /** "BHV-003, 004, 005" → [BHV-003, BHV-004, BHV-005]. */
    static List<String> behaviourIds(String cell) {
        List<String> ids = new ArrayList<>();
        Matcher m = NUMBER.matcher(cell);
        while (m.find()) {
            ids.add("BHV-" + m.group(1));
        }
        return ids;
    }
}
