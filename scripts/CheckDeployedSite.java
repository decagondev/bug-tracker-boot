import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * After a deploy: does the live docs site serve exactly the files in the built folder? Fetches every
 * file of {@code dist/docs-site} from the site (index.html as "/") and compares the bytes, so a stale
 * or partial deploy fails loudly instead of quietly showing an old slice.
 *
 * <pre>
 *   java scripts/CheckDeployedSite.java https://bugzooky-modernization.vortixwave.com/ [dist/docs-site]
 * </pre>
 *
 * Exit 0 when every file matches, 1 when any differs or is missing, 2 on bad arguments.
 */
public class CheckDeployedSite {

    public static void main(String[] args) throws Exception {
        if (args.length < 1 || args.length > 2) {
            System.err.println("Usage: java scripts/CheckDeployedSite.java <site URL> [built folder]");
            System.exit(2);
        }
        URI site = URI.create(args[0].endsWith("/") ? args[0] : args[0] + "/");
        Path dist = Path.of(args.length > 1 ? args[1] : "dist/docs-site");
        if (!Files.isRegularFile(dist.resolve("index.html"))) {
            System.err.println("No built site in " + dist + " (run java scripts/BuildDocsSite.java)");
            System.exit(2);
        }
        HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(15)).build();
        List<Path> files;
        try (Stream<Path> s = Files.walk(dist)) {
            files = s.filter(Files::isRegularFile).sorted().toList();
        }
        List<String> problems = new ArrayList<>();
        for (Path file : files) {
            String rel = dist.relativize(file).toString().replace('\\', '/');
            URI url = site.resolve(rel.equals("index.html") ? "" : rel);
            // A cache-busting query so a CDN edge can't answer from an old copy.
            URI fresh = URI.create(url + (url.getQuery() == null ? "?" : "&") + "check=" + System.nanoTime());
            HttpResponse<byte[]> r = fetch(http, fresh);
            if (r == null) {
                problems.add(rel + ": no response from " + url);
            } else if (r.statusCode() != 200) {
                problems.add(rel + ": HTTP " + r.statusCode() + " from " + url);
            } else if (!Arrays.equals(r.body(), Files.readAllBytes(file))) {
                problems.add(rel + ": the live copy differs from " + file);
            }
        }
        if (!problems.isEmpty()) {
            problems.forEach(p -> System.err.println("DEPLOY CHECK: " + p));
            System.exit(1);
        }
        System.out.println("Deploy check OK: " + files.size() + " files at " + site + " match " + dist);
    }

    private static HttpResponse<byte[]> fetch(HttpClient http, URI url) throws InterruptedException {
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                return http.send(HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(30))
                        .header("Cache-Control", "no-cache").GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            } catch (IOException e) {
                Thread.sleep(1000L * attempt);
            }
        }
        return null;
    }
}
