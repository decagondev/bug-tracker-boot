import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Takes a gallery shot (docs/gallery.md) with headless Edge or Chrome, driven over the DevTools protocol
 * with the JDK's own WebSocket client: no download, and a throwaway browser profile, so the shot never
 * sees your own sign-ins. Since W6.S3, for screens that need a few steps before the picture (Swagger UI
 * after "Try it out" and "Execute"), until Playwright arrives in W7.S6.
 *
 * <p>Usage: {@code java scripts/GalleryShot.java <out.jpg|png> <step>...}, the steps in order:
 * <ul>
 *   <li>{@code go=<url>}: open the address and wait for it to load;</li>
 *   <li>{@code js=<script>}: run JavaScript in the page;</li>
 *   <li>{@code until=<expression>}: wait (up to 20 s) until the JavaScript expression is true;</li>
 *   <li>{@code login=<context root>,<user>,<password>}: log in through the app's login page (seed
 *   test users on a local app only);</li>
 *   <li>{@code size=<width>x<height>}: the window size (default 1280x800).</li>
 * </ul>
 */
public class GalleryShot {

    private static final List<Path> BROWSERS = List.of(
            Path.of("C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe"),
            Path.of("C:/Program Files/Microsoft/Edge/Application/msedge.exe"),
            Path.of("C:/Program Files/Google/Chrome/Application/chrome.exe"));
    private static final Duration WAIT = Duration.ofSeconds(20);

    private final WebSocket socket;
    private final Map<Integer, CompletableFuture<String>> pending = new ConcurrentHashMap<>();
    private int nextId = 1;

    private GalleryShot(WebSocket socket) {
        this.socket = socket;
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: java scripts/GalleryShot.java <out.jpg|png> <step>...");
            System.exit(2);
        }
        Path out = Path.of(args[0]);
        Path browser = BROWSERS.stream().filter(Files::isRegularFile).findFirst()
                .orElseThrow(() -> new IllegalStateException("No Edge or Chrome found"));
        Path profile = Files.createTempDirectory("gallery-shot-");
        Process process = new ProcessBuilder(browser.toString(), "--headless=new", "--disable-gpu",
                "--no-first-run", "--no-default-browser-check", "--hide-scrollbars", "--remote-debugging-port=0",
                "--user-data-dir=" + profile, "about:blank").redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        try {
            String port = devToolsPort(profile);
            HttpClient http = HttpClient.newHttpClient();
            String targets = http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/json/list"))
                    .build(), HttpResponse.BodyHandlers.ofString()).body();
            Matcher page = Pattern.compile("\"type\"\\s*:\\s*\"page\"[^}]*?\"webSocketDebuggerUrl\"\\s*:\\s*\"([^\"]+)\"",
                    Pattern.DOTALL).matcher(targets);
            if (!page.find()) {
                page = Pattern.compile("\"webSocketDebuggerUrl\"\\s*:\\s*\"(ws://[^\"]+/page/[^\"]+)\"").matcher(targets);
                if (!page.find()) {
                    throw new IllegalStateException("No page target in " + targets);
                }
            }
            GalleryShot shot = connect(http, page.group(1));
            shot.size(1280, 800);
            for (int i = 1; i < args.length; i++) {
                shot.step(args[i]);
            }
            String format = out.toString().endsWith(".png") ? "png" : "jpeg";
            String result = shot.call("Page.captureScreenshot", "{\"format\":\"" + format + "\""
                    + (format.equals("jpeg") ? ",\"quality\":82" : "") + "}");
            Files.write(out, Base64.getDecoder().decode(field(result, "data")));
            System.out.println("Saved " + out + " (" + Files.size(out) / 1024 + " KB)");
            shot.socket.sendClose(WebSocket.NORMAL_CLOSURE, "done");
        } finally {
            process.destroy();
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly();
            }
            deleteQuietly(profile);
        }
    }

    private void step(String step) throws Exception {
        int eq = step.indexOf('=');
        String kind = step.substring(0, eq);
        String value = step.substring(eq + 1);
        switch (kind) {
            case "go" -> {
                call("Page.navigate", "{\"url\":" + json(value) + "}");
                until("document.readyState === 'complete' && location.href !== 'about:blank'");
            }
            case "js" -> evaluate(value);
            case "until" -> until(value);
            case "size" -> {
                String[] wh = value.split("x");
                size(Integer.parseInt(wh[0]), Integer.parseInt(wh[1]));
            }
            case "login" -> {
                String[] parts = value.split(",", 3);
                step("go=" + parts[0] + "/login");
                evaluate("document.querySelector('input[name=username]').value=" + json(parts[1])
                        + ";document.querySelector('input[name=password]').value=" + json(parts[2])
                        + ";document.querySelector('input[name=login]').click()");
                until("document.readyState === 'complete' && !location.pathname.endsWith('/login')");
            }
            default -> throw new IllegalArgumentException("Unknown step " + step);
        }
    }

    private void size(int width, int height) throws Exception {
        call("Emulation.setDeviceMetricsOverride",
                "{\"width\":" + width + ",\"height\":" + height + ",\"deviceScaleFactor\":1,\"mobile\":false}");
    }

    private String evaluate(String script) throws Exception {
        String result = call("Runtime.evaluate", "{\"expression\":" + json(script) + ",\"awaitPromise\":true,\"returnByValue\":true}");
        if (result.contains("\"exceptionDetails\"")) {
            throw new IllegalStateException("Script failed: " + script + "\n" + result);
        }
        return result;
    }

    private void until(String expression) throws Exception {
        long deadline = System.nanoTime() + WAIT.toNanos();
        while (true) {
            try {
                if (evaluate("!!(" + expression + ")").contains("\"value\":true")) {
                    return;
                }
            } catch (IllegalStateException navigatingAway) {
                // the page changed under the script; ask again
            }
            if (System.nanoTime() > deadline) {
                throw new IllegalStateException("Timed out waiting for " + expression);
            }
            Thread.sleep(200);
        }
    }

    private String call(String method, String params) throws Exception {
        int id;
        CompletableFuture<String> answer = new CompletableFuture<>();
        synchronized (this) {
            id = nextId++;
        }
        pending.put(id, answer);
        socket.sendText("{\"id\":" + id + ",\"method\":\"" + method + "\",\"params\":" + params + "}", true).join();
        String result = answer.get(WAIT.toSeconds() * 2, TimeUnit.SECONDS);
        if (result.contains("\"error\":{")) {
            throw new IllegalStateException(method + " failed: " + result);
        }
        return result;
    }

    private static GalleryShot connect(HttpClient http, String url) {
        StringBuilder partial = new StringBuilder();
        GalleryShot[] self = new GalleryShot[1];
        WebSocket socket = http.newWebSocketBuilder().buildAsync(URI.create(url), new WebSocket.Listener() {
            @Override
            public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                partial.append(data);
                if (last) {
                    String message = partial.toString();
                    partial.setLength(0);
                    Matcher id = Pattern.compile("^\\{\"id\":(\\d+)").matcher(message);
                    if (id.find()) {
                        CompletableFuture<String> answer = self[0].pending.remove(Integer.parseInt(id.group(1)));
                        if (answer != null) {
                            answer.complete(message);
                        }
                    }
                }
                ws.request(1);
                return null;
            }
        }).join();
        self[0] = new GalleryShot(socket);
        return self[0];
    }

    private static String devToolsPort(Path profile) throws Exception {
        Path file = profile.resolve("DevToolsActivePort");
        long deadline = System.nanoTime() + WAIT.toNanos();
        while (!Files.isRegularFile(file) || Files.readAllLines(file).isEmpty()) {
            if (System.nanoTime() > deadline) {
                throw new IllegalStateException("The browser didn't start");
            }
            Thread.sleep(100);
        }
        return Files.readAllLines(file).get(0).strip();
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\":\"([^\"]*)\"").matcher(json);
        if (!m.find()) {
            throw new IllegalStateException("No " + name + " in " + json.substring(0, Math.min(300, json.length())));
        }
        return m.group(1);
    }

    private static String json(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    private static void deleteQuietly(Path dir) {
        try (var paths = Files.walk(dir)) {
            List<Path> all = new ArrayList<>(paths.toList());
            java.util.Collections.reverse(all);
            for (Path p : all) {
                try {
                    Files.deleteIfExists(p);
                } catch (Exception lockedByTheBrowserStillClosing) {
                    // left for the system's temp clean-up
                }
            }
        } catch (Exception ignored) {
            // nothing to clean
        }
    }
}
