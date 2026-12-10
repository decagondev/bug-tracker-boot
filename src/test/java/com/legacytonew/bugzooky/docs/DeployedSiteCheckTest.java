package com.legacytonew.bugzooky.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code scripts/CheckDeployedSite.java} against a stand-in host serving whatever we tell it to. */
class DeployedSiteCheckTest {

    @TempDir
    Path dist;

    private HttpServer host;
    private final Map<String, byte[]> served = new java.util.concurrent.ConcurrentHashMap<>();
    /** Served once in place of the real file, then forgotten. */
    private final Map<String, byte[]> staleOnce = new java.util.concurrent.ConcurrentHashMap<>();

    @BeforeEach
    void start() throws Exception {
        Files.createDirectories(dist.resolve("assets"));
        put("index.html", "<html>v2</html>");
        put("content.js", "window.BZ_DOCS = {devlog: \"W1.S14\"};");
        put("assets/app.js", "app();");
        host = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        host.createContext("/", ex -> {
            String path = ex.getRequestURI().getPath();
            String rel = path.equals("/") ? "index.html" : path.substring(1);
            byte[] stale = staleOnce.remove(rel);
            byte[] body = stale != null ? stale : served.get(rel);
            ex.sendResponseHeaders(body == null ? 404 : 200, body == null ? -1 : body.length);
            if (body != null) {
                ex.getResponseBody().write(body);
            }
            ex.close();
        });
        host.start();
    }

    @AfterEach
    void stop() {
        host.stop(0);
    }

    @Test
    void anExactDeployPasses() throws Exception {
        assertThat(check()).startsWith("0:").contains("3 files");
    }

    @Test
    void aStaleFileFails() throws Exception {
        served.put("content.js", "window.BZ_DOCS = {devlog: \"W1.S3\"};".getBytes(StandardCharsets.UTF_8));
        assertThat(check()).startsWith("1:").contains("content.js: the live copy differs");
    }

    @Test
    void BUG026_aFileThatCatchesUpWithinTheWaitPasses() throws Exception {
        // The first fetch gets the old copy, every later one the new: like an edge that hasn't caught up.
        // Counting requests, not time, because the checker takes a variable while to start.
        staleOnce.put("content.js", "old".getBytes(StandardCharsets.UTF_8));

        String result = check("--wait=30");

        assertThat(result).startsWith("0:").contains("3 files").contains("(after ");
        assertThat(staleOnce).as("the stale copy was served").isEmpty();
    }

    @Test
    void aMissingFileFails() throws Exception {
        served.remove("assets/app.js");
        assertThat(check()).startsWith("1:").contains("assets/app.js: HTTP 404");
    }

    private void put(String rel, String text) throws Exception {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        Files.write(dist.resolve(rel), bytes);
        served.put(rel, bytes);
    }

    private String check() throws Exception {
        return check("--wait=0");
    }

    private String check(String wait) throws Exception {
        Process p = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"),
                Path.of("scripts", "CheckDeployedSite.java").toAbsolutePath().toString(), wait,
                "http://127.0.0.1:" + host.getAddress().getPort() + "/", dist.toString())
                .redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return p.waitFor() + ":" + out;
    }
}
