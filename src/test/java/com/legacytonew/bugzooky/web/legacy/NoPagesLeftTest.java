package com.legacytonew.bugzooky.web.legacy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Wave 9's exit (W9.S4): the React app is the only UI. No template, no page controller and no template
 * engine remain; what the server sends a browser is the app's build and the API.
 */
class NoPagesLeftTest {

    private static final Path MAIN = Path.of("src/main");

    @Test
    void theAppHasNoTemplateAndNoFileOfThePages() throws IOException {
        try (Stream<Path> files = Files.walk(MAIN.resolve("resources"))) {
            List<String> left = files.filter(Files::isRegularFile).map(p -> MAIN.resolve("resources").relativize(p).toString().replace('\\', '/'))
                    .filter(p -> p.startsWith("templates/") || p.startsWith("static/bugzooky/")).toList();
            assertThat(left).isEmpty();
        }
    }

    @Test
    void noPageControllerIsLeft() throws IOException {
        assertThat(MAIN.resolve("java/com/legacytonew/bugzooky/web/mvc")).doesNotExist();
        try (Stream<Path> files = Files.walk(MAIN.resolve("java"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file, StandardCharsets.UTF_8);
                assertThat(source).as(file + " renders no view").doesNotContain("org.springframework.ui.Model")
                        .doesNotContain("ModelAndView").doesNotContain("org.thymeleaf");
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"org.thymeleaf.TemplateEngine", "org.thymeleaf.spring6.SpringTemplateEngine"})
    void noTemplateEngineIsOnTheClasspath(String className) {
        assertThatThrownBy(() -> Class.forName(className)).isInstanceOf(ClassNotFoundException.class);
    }

    @Test
    void theBuildNamesNoTemplateEngine() throws IOException {
        assertThat(Files.readString(Path.of("pom.xml"), StandardCharsets.UTF_8)).doesNotContain("thymeleaf");
    }
}
