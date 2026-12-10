package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * GR-08 ({@code scripts/CheckDependencies.java}) against a stand-in for OSV.dev: HIGH and CRITICAL
 * advisories fail unless suppressed and unexpired; MEDIUM ones are only reported; test-scoped
 * dependencies are not checked.
 */
class DependencyCheckTest {

    private static final Map<String, String> ADVISORIES = Map.of(
            "GHSA-high-0001", advisory("GHSA-high-0001", "CVE-2099-0001", "HIGH"),
            "GHSA-crit-0002", advisory("GHSA-crit-0002", "CVE-2099-0002", "CRITICAL"),
            "GHSA-mod-0003", advisory("GHSA-mod-0003", "CVE-2099-0003", "MODERATE"));

    @TempDir
    Path dir;

    private HttpServer osv;
    private final List<String> queried = new ArrayList<>();

    @BeforeEach
    void startFakeOsv() throws IOException {
        osv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        osv.createContext("/v1/querybatch", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            queried.add(body);
            // Answers by position: lib-a has a HIGH and a MODERATE advisory, lib-b a CRITICAL one.
            int count = body.split("\"package\"", -1).length - 1;
            StringBuilder r = new StringBuilder("{\"results\":[");
            for (int i = 0; i < count; i++) {
                r.append(i == 0 ? "" : ",").append(switch (i) {
                    case 0 -> "{\"vulns\":[{\"id\":\"GHSA-high-0001\",\"modified\":\"x\"},{\"id\":\"GHSA-mod-0003\"}]}";
                    case 1 -> "{\"vulns\":[{\"id\":\"GHSA-crit-0002\"}]}";
                    default -> "{}";
                });
            }
            respond(ex, r.append("]}").toString());
        });
        osv.createContext("/v1/vulns/", ex -> {
            String id = ex.getRequestURI().getPath().substring("/v1/vulns/".length());
            respond(ex, ADVISORIES.get(id));
        });
        osv.start();
    }

    @AfterEach
    void stop() {
        osv.stop(0);
    }

    @Test
    void highAndCriticalAdvisoriesFailAndOnlyShippedDependenciesAreChecked() throws Exception {
        GitRepo.Result r = check("");
        assertThat(r.exit()).isEqualTo(1);
        assertThat(r.output()).contains("3 dependencies, 3 advisories, 0 suppressed, 2 failing",
                "GHSA-high-0001", "GHSA-crit-0002").doesNotContain("FAILS");
        assertThat(queried.get(0)).contains("org.example:lib-a", "org.example:lib-b", "org.example:lib-c")
                .doesNotContain("junit");
        assertThat(Files.readString(dir.resolve("report/osv-report.md")))
                .contains("| pkg:maven/org.example/lib-a@1.0 | GHSA-mod-0003 | CVE-2099-0003 | MEDIUM | reported |");
    }

    @Test
    void aSuppressionByAliasOrIdWithAFutureExpiryPasses() throws Exception {
        String future = LocalDate.now().plusDays(30) + "Z";
        GitRepo.Result r = check("<suppress until=\"" + future + "\"><notes>RISK-002</notes>"
                + "<packageUrl regex=\"true\">^pkg:maven/org\\.example/lib-a@</packageUrl><cve>CVE-2099-0001</cve></suppress>"
                + "<suppress until=\"" + future + "\"><notes>RISK-002</notes><vulnerabilityName>GHSA-crit-0002</vulnerabilityName></suppress>");
        assertThat(r.exit()).as(r.output()).isZero();
        assertThat(r.output()).contains("2 suppressed, 0 failing");
    }

    @Test
    void anExpiredOrMismatchedSuppressionFails() throws Exception {
        String past = LocalDate.now().minusDays(1) + "Z";
        String future = LocalDate.now().plusDays(30) + "Z";
        GitRepo.Result r = check("<suppress until=\"" + past + "\"><notes>RISK-002</notes><cve>CVE-2099-0001</cve></suppress>"
                + "<suppress until=\"" + future + "\"><notes>RISK-002</notes>"
                + "<packageUrl regex=\"true\">^pkg:maven/org\\.example/lib-a@</packageUrl><cve>CVE-2099-0002</cve></suppress>");
        assertThat(r.exit()).isEqualTo(1);
        assertThat(r.output()).contains("0 suppressed, 2 failing");
        assertThat(Files.readString(dir.resolve("report/osv-report.md"))).contains("**FAILS** (suppression expired");
    }

    private GitRepo.Result check(String suppressions) throws Exception {
        Path list = dir.resolve("dependency-list.txt");
        Files.writeString(list, String.join("\n",
                "The following files have been resolved:",
                "   org.example:lib-a:jar:1.0:compile -- module lib.a",
                "   org.example:lib-b:jar:2.1.3:runtime",
                "   org.example:lib-c:jar:sources:3.0:provided",
                "   org.junit:junit:jar:4.13:test"), StandardCharsets.UTF_8);
        Path xml = dir.resolve("suppressions.xml");
        Files.writeString(xml, "<suppressions xmlns=\"https://jeremylong.github.io/DependencyCheck/dependency-suppression.1.3.xsd\">"
                + suppressions + "</suppressions>", StandardCharsets.UTF_8);
        Process p = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"),
                "-Dosv.url=http://127.0.0.1:" + osv.getAddress().getPort(),
                Path.of("scripts", "CheckDependencies.java").toAbsolutePath().toString(),
                list.toString(), xml.toString(), dir.resolve("report").toString())
                .redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new GitRepo.Result(p.waitFor(), out);
    }

    private static String advisory(String id, String cve, String severity) {
        return "{\"id\":\"" + id + "\",\"summary\":\"A \\\"test\\\" advisory | with a pipe\\u00e9\",\"aliases\":[\"" + cve
                + "\"],\"database_specific\":{\"severity\":\"" + severity + "\",\"github_reviewed\":true,\"cwe_ids\":[]},"
                + "\"severity\":[{\"type\":\"CVSS_V3\",\"score\":\"CVSS:3.1/AV:N\"}],\"affected\":[{\"ranges\":null,\"n\":1.5e2}]}";
    }

    private static void respond(HttpExchange ex, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(200, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }
}
