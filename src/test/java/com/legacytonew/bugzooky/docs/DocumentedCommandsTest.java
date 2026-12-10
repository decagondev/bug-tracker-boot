package com.legacytonew.bugzooky.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Every command the guides tell you to run must exist (BUG-025): each Maven profile ({@code -P…} on a
 * {@code mvnw} line) is in {@code pom.xml}, each {@code -D<property>=} is read somewhere in the build or
 * tests, and each {@code scripts/…} file is there. The devlog and bug log are history and may name things
 * that have since gone, so they aren't checked.
 */
class DocumentedCommandsTest {

    private static final List<Path> GUIDES = List.of(Path.of("docs/README.md"), Path.of("docs/quality-strategy.md"),
            Path.of("docs/PRD.md"));
    /** Read by Maven, Surefire, JaCoCo or the JVM, not by our code. */
    private static final Set<String> BUILT_IN = Set.of("test", "groups", "skipTests", "jacoco.skip", "user.language",
            "user.country", "maven.repo.local");
    private static final Pattern PROFILE = Pattern.compile("(?<![\\w-])-P([\\w-]+)");
    private static final Pattern PROPERTY = Pattern.compile("(?<![\\w-])-D([a-zA-Z][\\w.]*)=");
    private static final Pattern SCRIPT = Pattern.compile("scripts/[\\w./-]+?\\.(?:java|sh|ps1)\\b|scripts/hooks/[\\w-]+");

    @Test
    void everyDocumentedProfilePropertyAndScriptExists() throws IOException {
        String pom = Files.readString(Path.of("pom.xml"), StandardCharsets.UTF_8);
        String code = pom + sources("src") + sources("scripts") + sources(".github");
        List<String> missing = new ArrayList<>();
        for (Path guide : GUIDES) {
            String text = Files.readString(guide, StandardCharsets.UTF_8);
            for (String line : text.split("\\R")) {
                if (line.contains("mvnw")) {
                    for (String profile : all(PROFILE, line)) {
                        if (!pom.contains("<id>" + profile + "</id>")) {
                            missing.add(guide + ": profile -P" + profile);
                        }
                    }
                }
            }
            for (String property : all(PROPERTY, text)) {
                if (!BUILT_IN.contains(property) && !code.contains("\"" + property + "\"") && !code.contains("${" + property + "}")
                        && !code.contains("<" + property + ">")) {
                    missing.add(guide + ": property -D" + property);
                }
            }
            for (String script : all(SCRIPT, text)) {
                if (!Files.exists(Path.of(script))) {
                    missing.add(guide + ": " + script);
                }
            }
        }
        assertThat(missing).as("documented but not in the repository").isEmpty();
    }

    private static Set<String> all(Pattern pattern, String text) {
        Set<String> found = new TreeSet<>();
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            found.add(m.groupCount() > 0 ? m.group(1) : m.group());
        }
        return found;
    }

    private static String sources(String root) {
        try (Stream<Path> files = Files.walk(Path.of(root))) {
            return files.filter(Files::isRegularFile)
                    .filter(p -> p.toString().matches(".*\\.(java|yml|properties|sh|ps1|xml)$"))
                    .map(p -> {
                        try {
                            return Files.readString(p, StandardCharsets.UTF_8);
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    }).collect(Collectors.joining("\n"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
