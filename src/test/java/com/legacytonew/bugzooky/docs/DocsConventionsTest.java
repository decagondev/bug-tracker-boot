package com.legacytonew.bugzooky.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Guardrail GR-17: the living docs stay in the formats the docs site parses ({@code docs/site/assets/app.js}),
 * every ID they mention exists, their links resolve, and diagrams are Mermaid. Parsing mirrors the
 * site: fenced code blocks are ignored, and so are quoted examples ("> ").
 */
class DocsConventionsTest {

    private static final Path DOCS = Path.of("docs");
    private static final List<String> DOC_FILES = List.of("PRD.md", "devlog.md", "bugs-and-mitigations.md",
            "parity-matrix.md", "quality-strategy.md", "README.md", "gallery.md", "parity/scorecards.md", "design.md");

    private static final Pattern WAVE = Pattern.compile("^### Wave (\\d+) — (.+)$");
    private static final Pattern SLICE_ROW = Pattern.compile("^\\|\\s*(W\\d+\\.S\\d+)\\s*\\|\\s*(.+?)\\s*\\|\\s*(.+?)\\s*\\|\\s*(.+?)\\s*\\|\\s*$");
    private static final Set<String> SLICE_STATUSES = Set.of("✅ Done", "⬜ Planned", "🔄 In progress", "⛔ Blocked");
    private static final Pattern FIELD = Pattern.compile("^- \\*\\*(.+?):\\*\\*\\s?(.*)$");
    private static final Pattern DEVLOG_HEADING = Pattern.compile("^(\\d{4}-\\d{2}-\\d{2}) — (.+)$");
    private static final Pattern BUG_HEADING = Pattern.compile("^((BUG|ENV|RISK)-\\d{3}) — (.+)$");
    private static final Pattern SLICE_ID = Pattern.compile("W(\\d+)\\.S(\\d+)");
    private static final Pattern WAVE_GATE = Pattern.compile("W(\\d+) gate");
    private static final Pattern SLICE_RANGE = Pattern.compile("W(\\d+)\\.S(\\d+)–W\\1\\.S(\\d+)");
    private static final Set<String> DEV_STATUSES = Set.of("Proposed", "Under review", "Approved", "Implemented", "Rejected");
    private static final Set<String> COVERAGE = Set.of("✅", "⬜", "➖");

    // ---------- the formats the site parses ----------

    @Test
    void everySliceRowInTheWaveTablesParses() {
        List<String> problems = new ArrayList<>();
        Map<String, String> slices = slices();
        boolean inWave = false;
        for (String line : codeFree("PRD.md")) {
            if (WAVE.matcher(line).matches()) {
                inWave = true;
            } else if (line.matches("^#{1,3} .*")) {
                inWave = false;
            } else if (inWave && line.matches("^\\|\\s*W\\d+\\.S\\d+.*")) {
                Matcher m = SLICE_ROW.matcher(line);
                if (!m.matches() || m.group(2).contains("|") && cells(line).size() != 4) {
                    problems.add("slice row isn't | id | title | epic | status |: " + line);
                } else if (!SLICE_STATUSES.contains(cells(line).get(3))) {
                    problems.add(m.group(1) + " status \"" + cells(line).get(3) + "\" is not one of " + SLICE_STATUSES);
                }
            }
        }
        assertThat(problems).isEmpty();
        assertThat(slices).as("slices in the PRD").hasSizeGreaterThan(90);
        // Slices are numbered 1..n within each wave, with no gaps or repeats.
        Map<Integer, List<Integer>> byWave = new LinkedHashMap<>();
        slices.keySet().forEach(id -> {
            Matcher m = SLICE_ID.matcher(id);
            m.matches();
            byWave.computeIfAbsent(Integer.parseInt(m.group(1)), w -> new ArrayList<>()).add(Integer.parseInt(m.group(2)));
        });
        byWave.forEach((wave, numbers) -> assertThat(numbers).as("Wave %d slice numbers", wave)
                .isEqualTo(java.util.stream.IntStream.rangeClosed(1, numbers.size()).boxed().toList()));
    }

    @Test
    void everyDevlogEntryHasTheTemplateFields() {
        List<String> problems = new ArrayList<>();
        Set<String> slices = slices().keySet();
        for (Entry e : entries("devlog.md", "Entries")) {
            Matcher h = DEVLOG_HEADING.matcher(e.heading);
            if (!h.matches()) {
                problems.add("devlog heading isn't \"YYYY-MM-DD — title\": " + e.heading);
            }
            for (String key : List.of("Wave / slice", "Status", "Commit", "What", "Why this way", "Learned", "Bugs", "Verified by", "Next")) {
                if (!e.fields.containsKey(key)) {
                    problems.add(e.heading + ": no \"" + key + "\" field");
                }
            }
            String slice = e.fields.getOrDefault("Wave / slice", "");
            Matcher id = SLICE_ID.matcher(slice);
            if (id.lookingAt() && !slices.contains(id.group())) {
                problems.add(e.heading + ": slice " + id.group() + " is not in the PRD");
            }
            boolean fromW1 = id.lookingAt() && Integer.parseInt(id.group(1)) >= 1;
            if (fromW1 && !e.fields.containsKey("Docs site")) {
                problems.add(e.heading + ": no \"Docs site\" field (required from Wave 1)");
            }
            if (!List.of("Done", "In progress", "Blocked", "Reverted").contains(e.fields.getOrDefault("Status", ""))) {
                problems.add(e.heading + ": status \"" + e.fields.get("Status") + "\"");
            }
        }
        assertThat(problems).isEmpty();
    }

    @Test
    void everyDoneSliceHasADevlogEntryAndTheLatestEntryIsForADoneSlice() {
        Set<String> logged = new TreeSet<>();
        List<Entry> entries = entries("devlog.md", "Entries");
        for (Entry e : entries) {
            String slice = e.fields.getOrDefault("Wave / slice", "");
            Matcher range = SLICE_RANGE.matcher(slice);
            if (range.lookingAt()) {
                for (int s = Integer.parseInt(range.group(2)); s <= Integer.parseInt(range.group(3)); s++) {
                    logged.add("W" + range.group(1) + ".S" + s);
                }
            } else {
                Matcher id = SLICE_ID.matcher(slice);
                if (id.lookingAt()) {
                    logged.add(id.group());
                }
            }
        }
        Set<String> done = slices().entrySet().stream().filter(s -> s.getValue().equals("✅ Done"))
                .map(Map.Entry::getKey).collect(Collectors.toCollection(TreeSet::new));
        assertThat(logged).as("Done slices need a devlog entry").containsAll(done);
        String latestSlice = entries.get(0).fields.get("Wave / slice");
        Matcher gate = WAVE_GATE.matcher(latestSlice);
        if (gate.lookingAt()) {
            // A wave gate's entry comes after the wave's last slice: every slice of the wave is Done.
            String prefix = "W" + gate.group(1) + ".S";
            assertThat(slices()).as("a wave gate needs every slice of its wave Done")
                    .allSatisfy((id, status) -> {
                        if (id.startsWith(prefix)) {
                            assertThat(status).as(id).isEqualTo("✅ Done");
                        }
                    });
            return;
        }
        Matcher latest = SLICE_ID.matcher(latestSlice);
        assertThat(latest.lookingAt()).isTrue();
        assertThat(slices()).as("the latest devlog entry's slice is marked Done or In progress in the PRD")
                .hasEntrySatisfying(latest.group(), status -> assertThat(status).isIn("✅ Done", "🔄 In progress"));
    }

    @Test
    void everyBugEntryHasAnIdTheRequiredFieldsAndAKnownStatus() {
        List<String> problems = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        Map<String, String> sectionPrefix = Map.of("Bugs", "BUG", "Environment", "ENV", "Legacy risks", "RISK");
        for (Entry e : entries("bugs-and-mitigations.md", "Bugs", "Environment", "Legacy risks")) {
            Matcher h = BUG_HEADING.matcher(e.heading);
            if (!h.matches()) {
                problems.add("heading isn't \"BUG-nnn — symptom\": " + e.heading);
                continue;
            }
            if (!ids.add(h.group(1))) {
                problems.add(h.group(1) + " is used twice");
            }
            if (!h.group(2).equals(sectionPrefix.get(e.section))) {
                problems.add(h.group(1) + " is in the " + e.section + " section");
            }
            for (String key : List.of("Status", "Severity", "Found")) {
                if (!e.fields.containsKey(key)) {
                    problems.add(h.group(1) + ": no \"" + key + "\" field");
                }
            }
            String status = e.fields.getOrDefault("Status", "");
            if (!status.matches("(?s)^(Open|Mitigated|Fixed|Deferred|Won't fix)\\b.*")) {
                problems.add(h.group(1) + ": status \"" + status + "\"");
            }
            String severity = e.fields.getOrDefault("Severity", "");
            if (!severity.matches("(?s)^(Blocker|High|Medium|Low)\\b.*")) {
                problems.add(h.group(1) + ": severity \"" + severity + "\"");
            }
        }
        assertThat(problems).isEmpty();
        assertThat(ids).hasSizeGreaterThan(20);
    }

    @Test
    void everyParityRowHasItsColumns() {
        List<String> problems = new ArrayList<>();
        Set<String> behaviours = new LinkedHashSet<>();
        for (String line : codeFree("parity-matrix.md")) {
            if (line.matches("^\\|\\s*BHV-\\d{3}\\s*\\|.*")) {
                List<String> c = cells(line);
                if (c.size() != 9) {
                    problems.add(c.get(0) + " has " + c.size() + " cells, not 9");
                    continue;
                }
                if (!behaviours.add(c.get(0))) {
                    problems.add(c.get(0) + " is used twice");
                }
                if (!c.get(4).matches("S\\d+|⬜|➖")) {
                    problems.add(c.get(0) + " smoke cell \"" + c.get(4) + "\"");
                }
                for (int i = 5; i < 9; i++) {
                    if (!COVERAGE.contains(c.get(i))) {
                        problems.add(c.get(0) + " coverage cell \"" + c.get(i) + "\"");
                    }
                }
            }
        }
        for (String line : codeFree("parity-matrix.md")) {
            if (line.matches("^\\|\\s*DEV-\\d{3}\\s*\\|.*")) {
                List<String> c = cells(line);
                if (c.size() != 6) {
                    problems.add(c.get(0) + " has " + c.size() + " cells, not 6");
                    continue;
                }
                if (!DEV_STATUSES.contains(c.get(5))) {
                    problems.add(c.get(0) + " status \"" + c.get(5) + "\"");
                }
                if (!SLICE_ID.matcher(c.get(4)).find() && !c.get(4).equals("—")) {
                    problems.add(c.get(0) + " names no slice: \"" + c.get(4) + "\"");
                }
            }
        }
        assertThat(problems).isEmpty();
        assertThat(behaviours).hasSizeGreaterThanOrEqualTo(50);
    }

    @Test
    void everyGalleryShotHasItsFieldsAndImage() {
        List<String> problems = new ArrayList<>();
        for (Entry e : entries("gallery.md", "Shots")) {
            for (String key : List.of("Slice", "Date", "Image", "Shows")) {
                if (!e.fields.containsKey(key)) {
                    problems.add(e.heading + ": no \"" + key + "\" field");
                }
            }
            String image = e.fields.getOrDefault("Image", "").replace("`", "").strip();
            if (!image.isEmpty() && !Files.exists(DOCS.resolve(image))) {
                problems.add(e.heading + ": image " + image + " doesn't exist");
            }
        }
        assertThat(problems).isEmpty();
    }

    // ---------- references and links ----------

    @Test
    void everyReferencedIdExists() {
        Set<String> defined = new TreeSet<>();
        defined.addAll(slices().keySet());
        for (Entry e : entries("bugs-and-mitigations.md", "Bugs", "Environment", "Legacy risks")) {
            Matcher h = BUG_HEADING.matcher(e.heading);
            if (h.matches()) {
                defined.add(h.group(1));
            }
        }
        for (String line : codeFree("parity-matrix.md")) {
            Matcher m = Pattern.compile("^\\|\\s*((?:BHV|DEV)-\\d{3})\\s*\\|").matcher(line);
            if (m.find()) {
                defined.add(m.group(1));
            }
        }
        for (String line : codeFree("quality-strategy.md")) {
            Matcher m = Pattern.compile("^\\|\\s*(GR-\\d{2})\\s*\\|").matcher(line);
            if (m.find()) {
                defined.add(m.group(1));
            }
        }
        for (String line : codeFree("PRD.md")) {
            Matcher m = Pattern.compile("^\\|\\s*(ADR-\\d{3})\\s*\\|").matcher(line);
            if (m.find()) {
                defined.add(m.group(1));
            }
            Matcher us = Pattern.compile("^- \\*\\*(US-\\d{2})\\*\\*").matcher(line);
            if (us.find()) {
                defined.add(us.group(1));
            }
        }
        Pattern reference = Pattern.compile("\\b(?:(?:BUG|ENV|RISK|BHV|DEV|ADR)-\\d{3}|GR-\\d{2}|US-\\d{2}|W\\d+\\.S\\d+)\\b");
        Set<String> missing = new TreeSet<>();
        for (String file : DOC_FILES) {
            for (String line : codeFree(file)) {
                if (line.startsWith(">")) {
                    continue; // quoted examples
                }
                Matcher m = reference.matcher(line);
                while (m.find()) {
                    if (!defined.contains(m.group())) {
                        missing.add(m.group() + " (" + file + ")");
                    }
                }
            }
        }
        assertThat(missing).as("IDs referenced but never defined").isEmpty();
    }

    @Test
    void linksBetweenDocsResolve() {
        Pattern link = Pattern.compile("\\[[^\\]]*\\]\\(([^)\\s]+)\\)");
        List<String> broken = new ArrayList<>();
        for (String file : DOC_FILES) {
            for (String line : codeFree(file)) {
                Matcher m = link.matcher(line);
                while (m.find()) {
                    String target = m.group(1);
                    if (target.matches("^[a-z]+:.*") || target.startsWith("<")) {
                        continue; // http:, https:, mailto:
                    }
                    String path = target.contains("#") ? target.substring(0, target.indexOf('#')) : target;
                    String anchor = target.contains("#") ? target.substring(target.indexOf('#') + 1) : null;
                    Path resolved = path.isEmpty() ? DOCS.resolve(file) : DOCS.resolve(path).normalize();
                    if (!Files.exists(resolved)) {
                        broken.add(file + ": " + target + " (no such file)");
                    } else if (anchor != null && resolved.toString().endsWith(".md") && !anchors(resolved).contains(anchor)) {
                        broken.add(file + ": " + target + " (no such heading)");
                    }
                }
            }
        }
        assertThat(broken).isEmpty();
    }

    // ---------- diagrams ----------

    @Test
    void diagramsAreMermaidNotTextArt() {
        Pattern art = Pattern.compile("[\\x{2500}-\\x{257F}\\x{25B2}-\\x{25BC}]|-{2,}>|<-{2,}|={2,}>");
        List<String> problems = new ArrayList<>();
        for (String file : DOC_FILES) {
            String fence = null;
            int n = 0;
            for (String line : read(file).split("\\R", -1)) {
                n++;
                String stripped = line.strip();
                if (stripped.startsWith("```")) {
                    fence = fence == null ? stripped.substring(3).strip() : null;
                    continue;
                }
                if (fence != null && !fence.equals("mermaid") && art.matcher(line).find()) {
                    problems.add(file + ":" + n + " text art in a ```" + fence + " block: " + stripped);
                }
            }
        }
        assertThat(problems).isEmpty();
    }

    // ---------- parsing, as the site does ----------

    private record Entry(String section, String heading, Map<String, String> fields) { }

    /** "### " entries inside the named "## " sections, with their "- **Key:** value" fields. */
    private static List<Entry> entries(String file, String... sections) {
        List<Entry> out = new ArrayList<>();
        String section = null;
        String heading = null;
        Map<String, String> fields = null;
        String key = null;
        for (String line : codeFree(file)) {
            if (line.startsWith("## ")) {
                section = List.of(sections).contains(line.substring(3).strip()) ? line.substring(3).strip() : null;
                heading = null;
                continue;
            }
            if (section == null) {
                continue;
            }
            if (line.startsWith("### ")) {
                heading = line.substring(4).strip();
                fields = new LinkedHashMap<>();
                out.add(new Entry(section, heading, fields));
                key = null;
                continue;
            }
            if (heading == null) {
                continue;
            }
            Matcher f = FIELD.matcher(line);
            if (f.matches()) {
                key = f.group(1);
                fields.put(key, f.group(2).strip());
            } else if (key != null && line.matches("^\\s{2,}\\S.*")) {
                fields.put(key, fields.get(key) + "\n" + line.strip());
            }
        }
        return out;
    }

    /** Slice id → status cell, from the wave tables in the PRD. */
    private static Map<String, String> slices() {
        Map<String, String> out = new LinkedHashMap<>();
        boolean inWave = false;
        for (String line : codeFree("PRD.md")) {
            if (WAVE.matcher(line).matches()) {
                inWave = true;
            } else if (line.matches("^#{1,3} .*")) {
                inWave = false;
            } else if (inWave) {
                Matcher m = SLICE_ROW.matcher(line);
                if (m.matches()) {
                    out.put(m.group(1), cells(line).get(cells(line).size() - 1));
                }
            }
        }
        return out;
    }

    private static List<String> cells(String line) {
        String inner = line.strip().replaceAll("^\\|", "").replaceAll("\\|$", "");
        return Stream.of(inner.split("\\|", -1)).map(String::strip).toList();
    }

    /** Lines with fenced code blocks blanked, like the site's codeFreeLines. */
    private static List<String> codeFree(String file) {
        List<String> out = new ArrayList<>();
        boolean inFence = false;
        for (String line : read(file).split("\\R", -1)) {
            if (line.strip().startsWith("```")) {
                inFence = !inFence;
                out.add("");
            } else {
                out.add(inFence ? "" : line);
            }
        }
        return out;
    }

    /** GitHub-style heading anchors of a markdown file. */
    private static Set<String> anchors(Path file) {
        Set<String> out = new LinkedHashSet<>();
        Map<String, Integer> seen = new LinkedHashMap<>();
        boolean inFence = false;
        for (String line : readPath(file).split("\\R")) {
            if (line.strip().startsWith("```")) {
                inFence = !inFence;
            }
            if (inFence || !line.matches("^#{1,6} .*")) {
                continue;
            }
            String text = line.replaceFirst("^#{1,6} ", "").strip().replaceAll("[`*_]", "");
            String slug = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFC)
                    .replaceAll("[^\\p{L}\\p{N} -]", "").replace(' ', '-');
            int count = seen.merge(slug, 1, Integer::sum);
            out.add(count == 1 ? slug : slug + "-" + (count - 1));
        }
        return out;
    }

    private static String read(String file) {
        return readPath(DOCS.resolve(file));
    }

    private static String readPath(Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
