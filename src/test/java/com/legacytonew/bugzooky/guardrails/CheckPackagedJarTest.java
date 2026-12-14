package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.stream.Stream;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * GR-18's script ({@code scripts/CheckPackagedJar.java}) against stand-in jars (W7.S2): each is a small JDK HTTP
 * server answering the addresses the script asks for, so the script's own rules are tested without building the
 * real jar, among them {@code --with-app}: the app's page is in the jar, answers, and its scripts load.
 */
class CheckPackagedJarTest {

    /** Answers like the app: the login form, the contract, Swagger UI, and the React app's page and script. */
    private static final String SERVER = """
            import com.sun.net.httpserver.HttpServer;
            import java.net.InetSocketAddress;
            import java.nio.charset.StandardCharsets;

            public class FakeApp {
                public static void main(String[] args) throws Exception {
                    int port = Integer.parseInt(args[0].substring("--server.port=".length()));
                    boolean scriptLoads = FakeApp.class.getResource("/script-loads") != null;
                    boolean deepLinks = FakeApp.class.getResource("/no-deep-links") == null;
                    HttpServer server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
                    server.createContext("/", exchange -> {
                        String path = exchange.getRequestURI().getPath();
                        String body = switch (path) {
                            case "/examples/login" -> "<form>";
                            case "/examples/api/v1/openapi.json" -> "{\\"openapi\\":\\"3.1.0\\"}";
                            case "/examples/swagger-ui/index.html" -> "swagger-ui";
                            case "/examples/app/bugs/3" -> deepLinks ? "<div id=\\"root\\"></div>" : null;
                            case "/examples/app/" -> "<div id=\\"root\\"></div>"
                                    + "<script type=\\"module\\" crossorigin src=\\"/examples/app/assets/index-1.js\\"></script>";
                            case "/examples/app/assets/index-1.js" -> scriptLoads ? "run()" : null;
                            default -> null;
                        };
                        byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
                        exchange.sendResponseHeaders(body == null ? 404 : 200, body == null ? -1 : bytes.length);
                        exchange.getResponseBody().write(bytes);
                        exchange.close();
                    });
                    server.start();
                }
            }
            """;

    @TempDir
    Path dir;

    private Path jar(String name, boolean withApp, boolean scriptLoads) throws Exception {
        Path source = dir.resolve("src").resolve("FakeApp.java");
        Path classes = dir.resolve("classes");
        if (!Files.exists(classes.resolve("FakeApp.class"))) {
            Files.createDirectories(source.getParent());
            Files.writeString(source, SERVER, StandardCharsets.UTF_8);
            int compiled = ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", classes.toString(),
                    source.toString());
            assertThat(compiled).as("the stand-in app compiles").isZero();
        }
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "FakeApp");
        Path jar = dir.resolve(name + ".jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar), manifest);
                Stream<Path> files = Files.list(classes)) {
            for (Path file : files.toList()) {
                add(out, file.getFileName().toString(), Files.readAllBytes(file));
            }
            if (withApp) {
                add(out, "BOOT-INF/classes/static/app/index.html", "<div id=\"root\"></div>".getBytes(StandardCharsets.UTF_8));
            }
            if (scriptLoads) {
                add(out, "script-loads", new byte[0]);
            }
            if (name.equals("no-deep-links")) {
                add(out, "no-deep-links", new byte[0]);
            }
        }
        return jar;
    }

    private static void add(JarOutputStream out, String name, byte[] bytes) throws IOException {
        out.putNextEntry(new JarEntry(name));
        out.write(bytes);
        out.closeEntry();
    }

    private record Run(int exit, String output) {
    }

    private static Run check(Path jar, String... flags) throws Exception {
        List<String> command = new java.util.ArrayList<>(List.of("java", "scripts/CheckPackagedJar.java", jar.toString()));
        command.addAll(List.of(flags));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        try (OutputStream ignored = process.getOutputStream()) {
            // nothing to send
        }
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(process.waitFor(150, TimeUnit.SECONDS)).as("the check finishes").isTrue();
        return new Run(process.exitValue(), output);
    }

    @Test
    void aJarThatAnswersPasses() throws Exception {
        Run run = check(jar("plain", false, false));

        assertThat(run.exit()).as(run.output()).isZero();
        assertThat(run.output()).contains("GR-18 OK").contains("answers 3 addresses").doesNotContain("React app");
    }

    @Test
    void withTheAppTheJarMustHoldItServeItAndLoadItsScripts() throws Exception {
        Run good = check(jar("app", true, true), "--with-app");
        assertThat(good.exit()).as(good.output()).isZero();
        assertThat(good.output()).contains("answers 5 addresses, the React app's scripts included");

        Run noDeepLinks = check(jar("no-deep-links", true, true), "--with-app");
        assertThat(noDeepLinks.exit()).isEqualTo(1);
        assertThat(noDeepLinks.output()).contains("/app/bugs/3 answered 404");

        Run noApp = check(jar("no-app", false, true), "--with-app");
        assertThat(noApp.exit()).isEqualTo(1);
        assertThat(noApp.output()).contains("holds no BOOT-INF/classes/static/app/index.html").contains("-Pfrontend");

        Run brokenScript = check(jar("broken-script", true, false), "--with-app");
        assertThat(brokenScript.exit()).isEqualTo(1);
        assertThat(brokenScript.output()).contains("/app/ loads /examples/app/assets/index-1.js, which answered 404");
        assertThat(ProcessHandle.allProcesses().filter(p -> p.info().commandLine().orElse("").contains("broken-script.jar")))
                .as("a failed check stops the app it started").isEmpty();
    }

    @Test
    void aMissingJarFails() throws Exception {
        Run run = check(dir.resolve("none.jar"));

        assertThat(run.exit()).isEqualTo(1);
        assertThat(run.output()).contains("GR-18 FAILED: no jar at");
    }
}
