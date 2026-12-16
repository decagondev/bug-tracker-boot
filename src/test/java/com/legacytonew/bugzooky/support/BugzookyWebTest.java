package com.legacytonew.bugzooky.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;

import com.legacytonew.bugzooky.testsupport.TestResetController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base class for tests that drive the running app over HTTP, as the React app's requests do.
 *
 * <p>Starts the whole app on a random port in the {@code test} profile. Before every test it opens a
 * fresh {@link WebClient} (new cookies, so no session) and resets the legacy data to its seed with
 * {@code POST /__test/reset}, so tests never depend on each other's changes.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles(TestResetController.PROFILE)
public abstract class BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path}")
    private String contextPath;

    protected WebClient web;

    /**
     * Whether this test checks what any back end must do (ADR-021), so that it may run against a back end named
     * with {@code -Dapi.external} ({@link BackEndTarget}). The API golden files and contract tests say yes; a
     * test of the Java back end's own workings keeps the embedded app.
     */
    protected boolean checksAnyBackEnd() {
        return false;
    }

    private URI target() {
        return BackEndTarget.choose(checksAnyBackEnd(), URI.create("http://localhost:" + port + contextPath));
    }

    @BeforeEach
    void freshSessionAndSeedData() {
        web = new WebClient(target());
        Page reset = web.post(TestResetController.PATH);
        assertThat(reset.status()).as("reset hook " + reset).isEqualTo(204);
    }

    /** A new client with no cookies, so a new session, keeping the data as it is (no reset). */
    protected void startNewSession() {
        web = new WebClient(target());
    }

    /** Logs in through the API, as the React app does, and returns its answer (200 with the person, or 401). */
    protected Page loginAs(String username, String password) {
        return web.json("POST", "/api/v1/auth/login", JSON.writeValueAsString(Map.of("username", username, "password", password)));
    }

    /** Logs in as the seed user {@code scooby} and checks it worked. */
    protected void loginAsScooby() {
        Page result = loginAs("scooby", "scooby");
        assertThat(result.status()).as("login " + result).isEqualTo(200);
    }

    /**
     * The bugs as the list shows them, in id order, one list of text cells per bug: id, the day it was opened
     * (ISO, or ""), short description, component, priority, status, owner's username. Read from the API.
     */
    protected List<List<String>> bugListRows() {
        Page list = web.get("/api/v1/bugs?sort=id&size=100");
        assertThat(list.status()).as(list.toString()).isEqualTo(200);
        List<List<String>> rows = new ArrayList<>();
        for (JsonNode bug : JSON.readTree(list.body()).get("items")) {
            rows.add(List.of(bug.get("id").asString(), text(bug.get("openDate")).replaceFirst("T.*", ""),
                    text(bug.get("shortDescription")), text(bug.path("component").path("name")), text(bug.get("priority")),
                    text(bug.get("status")), text(bug.path("owner").path("username"))));
        }
        return rows;
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() ? "" : node.asString();
    }
}
