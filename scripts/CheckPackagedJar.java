import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/**
 * GR-18 (since W6.S2, BUG-050): the packaged jar starts and answers. The tests run the app from the test
 * classpath, which holds test-only libraries the jar doesn't; this starts {@code java -jar} on a free port
 * and asks it for the API's contract and Swagger UI (and, until W9.S4 deleted the pages, the login page). With {@code --with-app} (W7.S2, a jar built with
 * {@code -Pfrontend}) the jar must also hold the React app and serve it at {@code /examples/app/}, with the
 * scripts its page loads.
 *
 * <p>Usage: {@code java scripts/CheckPackagedJar.java [target/bugzooky-boot.jar] [--with-app]}
 */
public class CheckPackagedJar {

    private static final Duration START_LIMIT = Duration.ofSeconds(120);

    /** Where {@code -Pfrontend} puts the React app's page in the jar, and what its address must answer. */
    static final String APP_ENTRY = "BOOT-INF/classes/static/app/index.html";
    static final String[] APP_CHECK = {"/app/", "<div id=\"root\">"};
    /** W9.S1: an address of one of the app's own screens gets the app's page too (a link, a reload, a bookmark). */
    static final String[] APP_DEEP_LINK = {"/app/bugs/3", "<div id=\"root\">"};

    /** Addresses that must answer 200 under the context root, with text each body must contain. */
    static final List<String[]> CHECKS = List.of(
            new String[] {"/api/v1/openapi.json", "\"openapi\":\"3."},
            new String[] {"/swagger-ui/index.html", "swagger-ui"});

    public static void main(String[] args) throws Exception {
        try {
            check(args);
        } catch (Failure failure) {
            System.err.println("GR-18 FAILED: " + failure.getMessage());
            System.exit(1);
        }
    }

    /** Throws {@link Failure}, so the {@code finally} that stops the started app still runs (W7.S2). */
    private static void check(String[] args) throws Exception {
        boolean withApp = java.util.Arrays.asList(args).contains("--with-app");
        Path jar = Path.of(java.util.Arrays.stream(args).filter(a -> !a.startsWith("--")).findFirst()
                .orElse("target/bugzooky-boot.jar"));
        if (!Files.isRegularFile(jar)) {
            fail("no jar at " + jar);
        }
        List<String[]> checks = new java.util.ArrayList<>(CHECKS);
        if (withApp) {
            try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(jar.toFile())) {
                if (zip.getEntry(APP_ENTRY) == null) {
                    fail(jar + " holds no " + APP_ENTRY + ": build it with -Pfrontend");
                }
            }
            checks.add(APP_CHECK);
            checks.add(APP_DEEP_LINK);
        }
        int port = freePort();
        Path log = Files.createTempFile("gr18-", ".log");
        Process app = new ProcessBuilder("java", "-jar", jar.toString(), "--server.port=" + port)
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            String root = "http://localhost:" + port + "/examples";
            HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
            long deadline = System.nanoTime() + START_LIMIT.toNanos();
            for (String[] check : checks) {
                HttpResponse<String> answer = null;
                while (answer == null) {
                    if (!app.isAlive()) {
                        fail("the jar stopped (exit " + app.exitValue() + ") before answering " + check[0]
                                + "\n" + causes(log));
                    }
                    if (System.nanoTime() > deadline) {
                        fail("the jar didn't answer " + check[0] + " within " + START_LIMIT.toSeconds() + " s\n"
                                + causes(log));
                    }
                    try {
                        answer = http.send(HttpRequest.newBuilder(URI.create(root + check[0])).build(),
                                HttpResponse.BodyHandlers.ofString());
                    } catch (IOException notListeningYet) {
                        Thread.sleep(500);
                    }
                }
                if (answer.statusCode() != 200 || !answer.body().contains(check[1])) {
                    fail(check[0] + " answered " + answer.statusCode() + " without " + check[1]);
                }
                if (check == APP_CHECK) {
                    List<String> scripts = scripts(answer.body());
                    if (scripts.isEmpty()) {
                        fail(check[0] + " loads no script from /examples/app/");
                    }
                    for (String script : scripts) {
                        int status = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + script))
                                .build(), HttpResponse.BodyHandlers.discarding()).statusCode();
                        if (status != 200) {
                            fail(check[0] + " loads " + script + ", which answered " + status);
                        }
                    }
                }
            }
            System.out.println("GR-18 OK: " + jar + " starts and answers " + checks.size() + " addresses"
                    + (withApp ? ", the React app's scripts included" : ""));
        } finally {
            app.destroy();
            if (!app.waitFor(20, java.util.concurrent.TimeUnit.SECONDS)) {
                app.destroyForcibly();
            }
            Files.deleteIfExists(log);
        }
    }

    /** The scripts a page of the React app loads from the app's own folder. */
    static List<String> scripts(String page) {
        return java.util.regex.Pattern.compile("<script[^>]*\\ssrc=\"(/examples/app/[^\"]+)\"").matcher(page)
                .results().map(m -> m.group(1)).toList();
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    /** The log's "Caused by" lines, or its last lines if it has none. */
    private static String causes(Path log) throws IOException {
        List<String> lines = Files.readAllLines(log);
        List<String> causes = lines.stream().filter(l -> l.startsWith("Caused by")).toList();
        List<String> shown = causes.isEmpty() ? lines.subList(Math.max(0, lines.size() - 15), lines.size()) : causes;
        return String.join("\n", shown);
    }

    private static void fail(String why) {
        throw new Failure(why);
    }

    /** A check that didn't pass: its message is why. */
    private static final class Failure extends RuntimeException {
        Failure(String why) {
            super(why, null, false, false);
        }
    }
}
