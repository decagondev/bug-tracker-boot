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
 * and asks it for the login page and the API contract.
 *
 * <p>Usage: {@code java scripts/CheckPackagedJar.java target/bugzooky-boot.jar}
 */
public class CheckPackagedJar {

    private static final Duration START_LIMIT = Duration.ofSeconds(120);

    /** Addresses that must answer 200 under the context root, with text each body must contain. */
    static final List<String[]> CHECKS = List.of(
            new String[] {"/login", "<form"},
            new String[] {"/api/v1/openapi.json", "\"openapi\":\"3."},
            new String[] {"/swagger-ui/index.html", "swagger-ui"});

    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args.length > 0 ? args[0] : "target/bugzooky-boot.jar");
        if (!Files.isRegularFile(jar)) {
            fail("no jar at " + jar);
        }
        int port = freePort();
        Path log = Files.createTempFile("gr18-", ".log");
        Process app = new ProcessBuilder("java", "-jar", jar.toString(), "--server.port=" + port)
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            String root = "http://localhost:" + port + "/examples";
            HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
            long deadline = System.nanoTime() + START_LIMIT.toNanos();
            for (String[] check : CHECKS) {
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
            }
            System.out.println("GR-18 OK: " + jar + " starts and answers " + CHECKS.size() + " addresses");
        } finally {
            app.destroy();
            if (!app.waitFor(20, java.util.concurrent.TimeUnit.SECONDS)) {
                app.destroyForcibly();
            }
            Files.deleteIfExists(log);
        }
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
        System.err.println("GR-18 FAILED: " + why);
        System.exit(1);
    }
}
