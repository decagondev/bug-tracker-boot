import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Guardrail GR-08: no shipped dependency with a HIGH or CRITICAL vulnerability (CVSS >= 7) unless it is
 * suppressed with a reason and an expiry date. Looks every non-test dependency up in OSV.dev (the
 * GitHub advisory database and others; no API key needed) and writes a report.
 *
 * <pre>
 *   ./mvnw -Psecurity verify
 *   java scripts/CheckDependencies.java target/dependency-list.txt quality/dependency-check-suppressions.xml target/dependency-check
 * </pre>
 *
 * Suppressions use OWASP dependency-check's format: a {@code <suppress until="YYYY-MM-DDZ">} with
 * {@code <notes>}, matching by {@code <cve>} or {@code <vulnerabilityName>} (an advisory id or alias),
 * optionally limited by {@code <packageUrl regex="true">}. Exit 0 when clean, 1 on an unsuppressed
 * HIGH or CRITICAL finding, 2 on a usage or network error.
 */
public class CheckDependencies {

    record Dependency(String group, String artifact, String version, String scope) {
        String name() { return group + ":" + artifact; }
        String purl() { return "pkg:maven/" + group + "/" + artifact + "@" + version; }
    }

    record Vuln(String id, Set<String> aliases, String severity, String summary) { }

    record Suppression(Set<String> ids, Pattern packageUrl, LocalDate until, String notes) { }

    private static final Pattern DEPENDENCY = Pattern.compile(
            "^\\s*([^:\\s]+):([^:\\s]+):[^:\\s]+:(?:[^:\\s]+:)?([^:\\s]+):(compile|runtime|provided|system)\\b");
    /** OSV.dev, or a stand-in for tests ({@code -Dosv.url=http://localhost:…}). */
    static final String OSV = System.getProperty("osv.url", "https://api.osv.dev");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            System.err.println("Usage: java scripts/CheckDependencies.java <dependency-list.txt> <suppressions.xml> <report-dir>");
            System.exit(2);
        }
        List<Dependency> deps = dependencies(Path.of(args[0]));
        List<Suppression> suppressions = suppressions(Path.of(args[1]));
        Map<Dependency, List<Vuln>> found = new LinkedHashMap<>();
        Map<String, Vuln> details = new TreeMap<>();
        try {
            List<List<String>> ids = query(deps);
            for (int i = 0; i < deps.size(); i++) {
                List<Vuln> vulns = new ArrayList<>();
                for (String id : ids.get(i)) {
                    vulns.add(details.computeIfAbsent(id, CheckDependencies::vuln));
                }
                if (!vulns.isEmpty()) {
                    found.put(deps.get(i), vulns);
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("GR-08: could not query OSV.dev: " + e.getMessage());
            System.exit(2);
        }
        StringBuilder report = new StringBuilder("# GR-08 dependency vulnerabilities (OSV.dev)\n\n")
                .append(deps.size()).append(" non-test dependencies checked on ").append(LocalDate.now()).append(".\n\n")
                .append("| Dependency | Advisory | Aliases | Severity | Status |\n|---|---|---|---|---|\n");
        List<String> failures = new ArrayList<>();
        int suppressed = 0;
        for (Map.Entry<Dependency, List<Vuln>> e : found.entrySet()) {
            for (Vuln v : e.getValue()) {
                boolean serious = v.severity().equals("HIGH") || v.severity().equals("CRITICAL");
                Suppression s = suppressions.stream().filter(x -> matches(x, e.getKey(), v)).findFirst().orElse(null);
                String status;
                if (s != null && s.until().isAfter(LocalDate.now())) {
                    status = "suppressed until " + s.until();
                    suppressed++;
                } else if (serious) {
                    status = s != null ? "**FAILS** (suppression expired " + s.until() + ")" : "**FAILS**";
                    failures.add(e.getKey().purl() + " " + v.id() + " " + v.aliases() + " " + v.severity() + ": " + v.summary());
                } else {
                    status = "reported";
                }
                report.append("| ").append(e.getKey().purl()).append(" | ").append(v.id()).append(" | ")
                        .append(String.join(", ", v.aliases())).append(" | ").append(v.severity()).append(" | ")
                        .append(status).append(" |\n");
            }
        }
        Path dir = Path.of(args[2]);
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("osv-report.md"), report.toString(), StandardCharsets.UTF_8);
        int total = found.values().stream().mapToInt(List::size).sum();
        System.out.println("GR-08: " + deps.size() + " dependencies, " + total + " advisories, " + suppressed
                + " suppressed, " + failures.size() + " failing; report in " + dir.resolve("osv-report.md"));
        if (!failures.isEmpty()) {
            failures.forEach(f -> System.err.println("GR-08: " + f));
            System.exit(1);
        }
    }

    static boolean matches(Suppression s, Dependency d, Vuln v) {
        boolean id = s.ids().contains(v.id()) || v.aliases().stream().anyMatch(s.ids()::contains);
        return id && (s.packageUrl() == null || s.packageUrl().matcher(d.purl()).find());
    }

    static List<Dependency> dependencies(Path list) throws IOException {
        Set<Dependency> out = new LinkedHashSet<>();
        for (String line : Files.readAllLines(list, StandardCharsets.UTF_8)) {
            Matcher m = DEPENDENCY.matcher(line);
            if (m.find()) {
                out.add(new Dependency(m.group(1), m.group(2), m.group(3), m.group(4)));
            }
        }
        if (out.isEmpty()) {
            throw new IOException("no dependencies in " + list);
        }
        return new ArrayList<>(out);
    }

    static List<Suppression> suppressions(Path file) throws Exception {
        List<Suppression> out = new ArrayList<>();
        if (!Files.exists(file)) {
            return out;
        }
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        NodeList list = factory.newDocumentBuilder().parse(file.toFile()).getElementsByTagNameNS("*", "suppress");
        for (int i = 0; i < list.getLength(); i++) {
            Element s = (Element) list.item(i);
            Set<String> ids = new LinkedHashSet<>();
            for (String tag : List.of("cve", "vulnerabilityName")) {
                NodeList n = s.getElementsByTagNameNS("*", tag);
                for (int j = 0; j < n.getLength(); j++) {
                    ids.add(n.item(j).getTextContent().strip());
                }
            }
            NodeList purl = s.getElementsByTagNameNS("*", "packageUrl");
            Pattern p = purl.getLength() == 0 ? null : Pattern.compile(purl.item(0).getTextContent().strip());
            String until = s.getAttribute("until").replace("Z", "");
            NodeList notes = s.getElementsByTagNameNS("*", "notes");
            out.add(new Suppression(ids, p, until.isEmpty() ? LocalDate.MIN : LocalDate.parse(until),
                    notes.getLength() == 0 ? "" : notes.item(0).getTextContent().strip()));
        }
        return out;
    }

    /** Advisory ids per dependency, in order, from OSV's batch query. */
    @SuppressWarnings("unchecked")
    static List<List<String>> query(List<Dependency> deps) throws IOException {
        StringBuilder body = new StringBuilder("{\"queries\":[");
        for (int i = 0; i < deps.size(); i++) {
            Dependency d = deps.get(i);
            body.append(i == 0 ? "" : ",").append("{\"package\":{\"ecosystem\":\"Maven\",\"name\":\"")
                    .append(d.name()).append("\"},\"version\":\"").append(d.version()).append("\"}");
        }
        body.append("]}");
        Map<String, Object> json = (Map<String, Object>) Json.parse(post(OSV + "/v1/querybatch", body.toString()));
        List<List<String>> out = new ArrayList<>();
        for (Object r : (List<Object>) json.get("results")) {
            List<String> ids = new ArrayList<>();
            Object vulns = ((Map<String, Object>) r).get("vulns");
            if (vulns != null) {
                for (Object v : (List<Object>) vulns) {
                    ids.add((String) ((Map<String, Object>) v).get("id"));
                }
            }
            out.add(ids);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    static Vuln vuln(String id) {
        try {
            Map<String, Object> v = (Map<String, Object>) Json.parse(get(OSV + "/v1/vulns/" + id));
            Set<String> aliases = new LinkedHashSet<>();
            Object a = v.get("aliases");
            if (a != null) {
                ((List<Object>) a).forEach(x -> aliases.add((String) x));
            }
            Object db = v.get("database_specific");
            String severity = db instanceof Map<?, ?> m && m.get("severity") instanceof String s ? s.toUpperCase() : "UNKNOWN";
            if (severity.equals("MODERATE")) {
                severity = "MEDIUM";
            }
            Object summary = v.getOrDefault("summary", v.getOrDefault("details", ""));
            String text = String.valueOf(summary).replaceAll("\\s+", " ").replace("|", "/");
            return new Vuln(id, aliases, severity, text.length() > 120 ? text.substring(0, 117) + "..." : text);
        } catch (IOException e) {
            throw new IllegalStateException("OSV lookup of " + id + " failed: " + e.getMessage(), e);
        }
    }

    static String post(String url, String body) throws IOException {
        return send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    static String get(String url) throws IOException {
        return send(HttpRequest.newBuilder(URI.create(url)).GET());
    }

    static String send(HttpRequest.Builder request) throws IOException {
        try {
            HttpResponse<String> r = HTTP.send(request.timeout(Duration.ofSeconds(60)).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (r.statusCode() != 200) {
                throw new IOException("HTTP " + r.statusCode() + " from " + r.uri());
            }
            return r.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    /** A minimal JSON reader: objects, arrays, strings, numbers, booleans and null. */
    static final class Json {
        private final String s;
        private int i;

        private Json(String s) { this.s = s; }

        static Object parse(String text) {
            Json j = new Json(text);
            Object v = j.value();
            j.ws();
            if (j.i != j.s.length()) {
                throw new IllegalArgumentException("trailing JSON at " + j.i);
            }
            return v;
        }

        private void ws() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
        }

        private Object value() {
            ws();
            char c = s.charAt(i);
            switch (c) {
                case '{': {
                    Map<String, Object> m = new LinkedHashMap<>();
                    i++;
                    ws();
                    if (s.charAt(i) == '}') { i++; return m; }
                    while (true) {
                        ws();
                        String k = string();
                        ws();
                        i++; // ':'
                        m.put(k, value());
                        ws();
                        if (s.charAt(i++) == '}') { return m; }
                    }
                }
                case '[': {
                    List<Object> l = new ArrayList<>();
                    i++;
                    ws();
                    if (s.charAt(i) == ']') { i++; return l; }
                    while (true) {
                        l.add(value());
                        ws();
                        if (s.charAt(i++) == ']') { return l; }
                    }
                }
                case '"':
                    return string();
                default: {
                    int start = i;
                    while (i < s.length() && ",}] \t\r\n".indexOf(s.charAt(i)) < 0) {
                        i++;
                    }
                    String word = s.substring(start, i);
                    return switch (word) {
                        case "true" -> Boolean.TRUE;
                        case "false" -> Boolean.FALSE;
                        case "null" -> null;
                        default -> Double.parseDouble(word);
                    };
                }
            }
        }

        private String string() {
            StringBuilder b = new StringBuilder();
            i++; // opening quote
            while (true) {
                char c = s.charAt(i++);
                if (c == '"') {
                    return b.toString();
                }
                if (c == '\\') {
                    char e = s.charAt(i++);
                    switch (e) {
                        case 'n' -> b.append('\n');
                        case 't' -> b.append('\t');
                        case 'r' -> b.append('\r');
                        case 'b' -> b.append('\b');
                        case 'f' -> b.append('\f');
                        case 'u' -> { b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; }
                        default -> b.append(e);
                    }
                } else {
                    b.append(c);
                }
            }
        }
    }
}
