package com.legacytonew.bugzooky.ops;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * W9.S6 (US-04): what the container image promises, read from the Dockerfile, so the promises hold without
 * Docker on the machine: a pinned base image, the jar alone, no root, the production profile, a health check.
 */
class ContainerImageTest {

    private static List<String> lines(String file) throws IOException {
        return Files.readAllLines(Path.of(file), StandardCharsets.UTF_8).stream().map(String::strip)
                .filter(l -> !l.isEmpty() && !l.startsWith("#")).toList();
    }

    @Test
    void theBaseImageIsAPinnedJavaRuntimeNotAJdkAndNotLatest() throws IOException {
        List<String> from = lines("Dockerfile").stream().filter(l -> l.startsWith("FROM ")).toList();

        assertThat(from).singleElement().asString().matches("FROM eclipse-temurin:21[\\w.-]*-jre[\\w.-]*@sha256:[0-9a-f]{64}");
    }

    @Test
    void theAppRunsAsItsOwnUserNotRoot() throws IOException {
        List<String> dockerfile = lines("Dockerfile");

        assertThat(dockerfile).filteredOn(l -> l.startsWith("USER ")).last().asString().matches("USER [1-9]\\d{3,}(:\\d+)?");
        assertThat(dockerfile.indexOf("USER 10001")).as("before the app starts").isLessThan(indexOfPrefix(dockerfile, "ENTRYPOINT "));
    }

    @Test
    void itRunsTheJarWithTheProductionProfileAndAnswersOn8080() throws IOException {
        List<String> dockerfile = lines("Dockerfile");

        assertThat(dockerfile).contains("COPY target/bugzooky-boot.jar /app/bugzooky-boot.jar", "EXPOSE 8080",
                "ENTRYPOINT [\"java\", \"-XX:MaxRAMPercentage=75\", \"-jar\", \"/app/bugzooky-boot.jar\"]");
        assertThat(dockerfile).as("it would make the JVM print a line that isn't JSON before the logs")
                .noneSatisfy(l -> assertThat(l).contains("JAVA_TOOL_OPTIONS"));
        assertThat(dockerfile).filteredOn(l -> l.startsWith("ENV ")).anySatisfy(l -> assertThat(l).contains("SPRING_PROFILES_ACTIVE=prod"));
        assertThat(dockerfile).as("one COPY: the jar is all the image adds").filteredOn(l -> l.startsWith("COPY ") || l.startsWith("ADD ")).hasSize(1);
    }

    @Test
    void itChecksItsOwnReadiness() throws IOException {
        assertThat(lines("Dockerfile")).filteredOn(l -> l.startsWith("HEALTHCHECK ")).singleElement().asString()
                .contains("/examples/actuator/health/readiness");
    }

    @Test
    void noPasswordOrKeyIsBakedIn() throws IOException {
        assertThat(String.join("\n", lines("Dockerfile")).toUpperCase()).doesNotContain("PASSWORD", "SECRET", "TOKEN", "_KEY");
    }

    @Test
    void theBuildSendsDockerOnlyTheJar() throws IOException {
        assertThat(lines(".dockerignore")).containsExactly("*", "!target/bugzooky-boot.jar");
    }

    private static int indexOfPrefix(List<String> lines, String prefix) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(prefix)) {
                return i;
            }
        }
        return -1;
    }
}
