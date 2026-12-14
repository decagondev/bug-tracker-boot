package com.legacytonew.bugzooky.ops;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import com.legacytonew.bugzooky.BugzookyApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * W9.S6 (US-04): with the {@code prod} profile each log line is one JSON object a log collector can read.
 * The app is started in a process of its own: logging is set up once for a JVM, so the tests' own JVM,
 * which has already started the app with other profiles, can't show it. It needs no database: the lines
 * read here are written before the app looks for one, and the process is stopped once they are read.
 */
class ProdLogsTest {

    @Test
    @Timeout(120)
    void theFirstLinesOfAProductionStartAreJsonWithTheServicesName() throws Exception {
        Process app = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), BugzookyApplication.class.getName(),
                "--spring.profiles.active=prod", "--server.port=0",
                "--BUGZOOKY_DB_URL=jdbc:postgresql://127.0.0.1:1/no-database-needed")
                .redirectErrorStream(true).start();
        List<String> lines = new ArrayList<>();
        try (BufferedReader out = new BufferedReader(new InputStreamReader(app.getInputStream(), StandardCharsets.UTF_8))) {
            for (String line = out.readLine(); line != null && lines.size() < 2; line = out.readLine()) {
                if (line.startsWith("{")) {
                    lines.add(line);
                }
            }
        } finally {
            app.descendants().forEach(ProcessHandle::destroyForcibly);
            app.destroyForcibly().waitFor(30, TimeUnit.SECONDS);
        }

        assertThat(lines).as("JSON lines on stdout").hasSize(2);
        for (String line : lines) {
            JsonNode entry = new ObjectMapper().readTree(line);
            assertThat(entry.get("@timestamp").asString()).matches("\\d{4}-\\d\\d-\\d\\dT.*Z");
            assertThat(entry.get("log").get("level").asString()).isEqualTo("INFO");
            assertThat(entry.get("log").get("logger").asString()).isNotBlank();
            assertThat(entry.get("message").asString()).isNotBlank();
            assertThat(entry.get("service").get("name").asString()).isEqualTo("bugzooky");
        }
        assertThat(lines.get(1)).as("the second line names the profiles").contains("prod").contains("postgres");
    }
}
