package com.legacytonew.bugzooky.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base class for tests that drive the running app over HTTP, like a browser.
 *
 * <p>Starts the whole app on a random port in the {@code test} profile. Before every test it opens a
 * fresh {@link WebClient} (new cookies, so no session) and resets the legacy data to its seed with
 * {@code POST /__test/reset}, so tests never depend on each other's changes.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles(TestResetController.PROFILE)
public abstract class BugzookyWebTest {

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path}")
    private String contextPath;

    protected WebClient web;

    @BeforeEach
    void freshSessionAndSeedData() {
        web = new WebClient(URI.create("http://localhost:" + port + contextPath));
        Page reset = web.post(TestResetController.PATH);
        assertThat(reset.status()).as("reset hook " + reset).isEqualTo(204);
    }

    /** A new client with no cookies, so a new session, keeping the data as it is (no reset). */
    protected void startNewSession() {
        web = new WebClient(URI.create("http://localhost:" + port + contextPath));
    }

    /** Logs in through the real login form and returns the page it redirects to (not followed). */
    protected Page loginAs(String username, String password) {
        return web.get("/login").formFor("Login.action")
                .set("username", username)
                .set("password", password)
                .submit("login");
    }

    /** Logs in as the seed user {@code scooby} and checks it worked. */
    protected void loginAsScooby() {
        Page result = loginAs("scooby", "scooby");
        assertThat(result.status()).as("login " + result).isEqualTo(302);
    }

    /** The bug list's rows as text cells, one list per bug: id, date, description, ... */
    protected List<List<String>> bugListRows() {
        Page list = web.get("/bugs");
        assertThat(list.status()).as(list.toString()).isEqualTo(200);
        return bugListRows(list);
    }

    /** The rows of an already fetched bug list page (also used by the smoke checks). */
    public static List<List<String>> bugListRows(Page list) {
        return list.doc().select("table.display tr.even, table.display tr.odd").stream()
                // The first cell is the bulk-edit checkbox; skip cells that hold only form inputs.
                .map(tr -> tr.select("td:not(:has(input))").stream().map(Element::text).collect(Collectors.toList()))
                .collect(Collectors.toList());
    }
}
