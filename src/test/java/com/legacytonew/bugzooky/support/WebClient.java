package com.legacytonew.bugzooky.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * A minimal browser for tests: keeps cookies (so the Stripes session survives between requests) and
 * never follows redirects on its own, so tests can assert them. Use {@link #follow(Page)} to go on.
 *
 * <p>Paths are relative to the app's context root, for example {@code "/bugs"}.
 * Absolute URLs (as found in pages and redirects) are used as they are.
 */
public final class WebClient {

    /** Sent with every request, like a browser does. Without it JSTL formats dates with Date.toString(). */
    public static final String DEFAULT_ACCEPT_LANGUAGE = "en-US";

    private final URI contextRoot;
    private final HttpClient http;
    private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    private String acceptLanguage = DEFAULT_ACCEPT_LANGUAGE;
    private boolean followsMovedAddresses;

    /** W17.S3: where this thread's answers are recorded, while a differential run listens; nowhere otherwise. */
    private static final ThreadLocal<java.util.function.Consumer<Page>> RECORDER = new ThreadLocal<>();

    /** Records every answer any client gets on this thread, until {@link #stopRecording()}. */
    public static void recordAnswers(java.util.function.Consumer<Page> recorder) {
        RECORDER.set(recorder);
    }

    public static void stopRecording() {
        RECORDER.remove();
    }

    public WebClient(URI contextRoot) {
        this.contextRoot = contextRoot;
        this.http = HttpClient.newBuilder()
                .cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    /** Changes the Accept-Language header (null sends none, like curl). Returns this client. */
    public WebClient acceptLanguage(String languageTag) {
        this.acceptLanguage = languageTag;
        return this;
    }

    public URI resolve(String pathOrUrl) {
        if (pathOrUrl.startsWith("http://") || pathOrUrl.startsWith("https://")) {
            return URI.create(pathOrUrl);
        }
        if (pathOrUrl.startsWith(contextRoot.getPath() + "/")) {
            return contextRoot.resolve(pathOrUrl); // already includes the context path (/examples/...)
        }
        return URI.create(contextRoot + pathOrUrl);
    }

    public Page get(String pathOrUrl) {
        return send(HttpRequest.newBuilder(resolve(pathOrUrl)).GET());
    }

    public Page post(String pathOrUrl) {
        return send(HttpRequest.newBuilder(resolve(pathOrUrl)).POST(HttpRequest.BodyPublishers.noBody()));
    }

    /**
     * Makes this client follow a page that moved for good (301) on a GET or HEAD, as a browser follows an
     * old bookmark: the parity driver opens the original's addresses on both apps, and this app moved them
     * (DEV-011, W4.S6). Returns this client.
     */
    public WebClient followingMovedAddresses() {
        this.followsMovedAddresses = true;
        return this;
    }

    /**
     * Makes this client fail on any 301 or 308, the answers to an address that moved (DEV-011): the parity
     * driver opens each app's own addresses from its route table (W4.S7), so one means the table or a page
     * still names an old address. Returns this client.
     */
    public WebClient refusingMovedAddresses() {
        this.refusesMovedAddresses = true;
        return this;
    }

    private boolean refusesMovedAddresses;

    /** The value of a cookie this client holds, if it holds one by that name. */
    public java.util.Optional<String> cookie(String name) {
        return cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals(name))
                .map(java.net.HttpCookie::getValue).findFirst();
    }

    /** The cookie itself, with its flags (HttpOnly, path), if this client holds one by that name. */
    public java.util.Optional<java.net.HttpCookie> cookieDetails(String name) {
        return cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals(name)).findFirst();
    }

    /**
     * The CSRF token as the {@code XSRF-TOKEN} cookie holds it (W6.S8), which the SPA's scripts read and send
     * back in the {@code X-XSRF-TOKEN} header. Asks the API who is logged in first if this client has no cookie yet.
     */
    public String apiToken() {
        if (cookie("XSRF-TOKEN").isEmpty()) {
            get("/api/v1/auth/me");
        }
        return cookie("XSRF-TOKEN").orElseThrow(() -> new IllegalStateException("No XSRF-TOKEN cookie was set"));
    }

    /**
     * A JSON request to the API (W6.S4) with this client's CSRF token in the {@code X-XSRF-TOKEN} header, as
     * the SPA sends it: the cookie's value (W6.S8).
     */
    public Page json(String method, String pathOrUrl, String json) {
        return jsonWithToken(method, pathOrUrl, json, apiToken());
    }

    /** As {@link #json}, with {@code token} in the {@code X-XSRF-TOKEN} header. */
    public Page jsonWithToken(String method, String pathOrUrl, String json, String token) {
        return send(HttpRequest.newBuilder(resolve(pathOrUrl)).header("Content-Type", "application/json")
                .header("X-XSRF-TOKEN", token).method(method, HttpRequest.BodyPublishers.ofString(json)));
    }

    /** As {@link #json}, without the CSRF token: what another site's page could send. */
    public Page jsonWithoutToken(String method, String pathOrUrl, String json) {
        return send(HttpRequest.newBuilder(resolve(pathOrUrl)).header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(json)));
    }

    /**
     * A multipart upload to the API (W6.S6): one part named {@code field} holding a file, with this client's
     * CSRF token in the {@code X-XSRF-TOKEN} header unless {@code withToken} is false. A null
     * {@code fileName} or {@code contentType} leaves that part of the header out.
     */
    public Page upload(String pathOrUrl, String field, String fileName, String contentType, byte[] data, boolean withToken) {
        String boundary = "----bugzooky" + Long.toHexString(System.nanoTime());
        java.io.ByteArrayOutputStream body = new java.io.ByteArrayOutputStream();
        String head = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + field + "\""
                + (fileName == null ? "" : "; filename=\"" + fileName + "\"") + "\r\n"
                + (contentType == null ? "" : "Content-Type: " + contentType + "\r\n") + "\r\n";
        body.writeBytes(head.getBytes(StandardCharsets.UTF_8));
        body.writeBytes(data);
        body.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest.Builder request = HttpRequest.newBuilder(resolve(pathOrUrl))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()));
        if (withToken) {
            request.header("X-XSRF-TOKEN", apiToken());
        }
        return send(request);
    }

    /** A form post of {@code formBody}, already URL-encoded, as {@code a=1&b=2}. */
    public Page post(String pathOrUrl, String formBody) {
        return post(resolve(pathOrUrl), "application/x-www-form-urlencoded", formBody.getBytes(StandardCharsets.UTF_8));
    }

    /** A request with any method and no body, such as HEAD. */
    public Page send(String method, String pathOrUrl) {
        return send(HttpRequest.newBuilder(resolve(pathOrUrl)).method(method, HttpRequest.BodyPublishers.noBody()));
    }

    Page post(URI uri, String contentType, byte[] body) {
        return send(HttpRequest.newBuilder(uri)
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body)));
    }

    /** Follows redirects from this page (at most 10), like a browser, and returns the final page. */
    public Page follow(Page page) {
        Page current = page;
        for (int hops = 0; hops < 10 && current.location().isPresent()
                && current.status() >= 300 && current.status() < 400; hops++) {
            current = get(current.uri().resolve(current.location().get()).toString());
        }
        return current;
    }

    private static Charset charsetOf(HttpResponse<?> r) {
        return r.headers().firstValue("Content-Type")
                .map(ct -> ct.replaceAll("(?i).*charset=\\s*\"?([^;\"\\s]+).*", "$1"))
                .filter(cs -> !cs.contains("/") && Charset.isSupported(cs))
                .map(Charset::forName)
                .orElse(StandardCharsets.UTF_8);
    }

    private Page send(HttpRequest.Builder request) {
        if (acceptLanguage != null) {
            request.header("Accept-Language", acceptLanguage);
        }
        HttpRequest built = request.timeout(Duration.ofSeconds(30)).build();
        try {
            HttpResponse<byte[]> r = http.send(built, HttpResponse.BodyHandlers.ofByteArray());
            if (followsMovedAddresses && r.statusCode() == 301 && ("GET".equals(built.method()) || "HEAD".equals(built.method()))
                    && r.headers().firstValue("Location").isPresent()) {
                return send(HttpRequest.newBuilder(built.uri().resolve(r.headers().firstValue("Location").get()))
                        .method(built.method(), HttpRequest.BodyPublishers.noBody()));
            }
            if (refusesMovedAddresses && (r.statusCode() == 301 || r.statusCode() == 308)) {
                throw new IllegalStateException(built.method() + " " + built.uri() + " answered " + r.statusCode() + " to "
                        + r.headers().firstValue("Location").orElse("?") + ": an address that moved, not in the route table");
            }
            Page page = new Page(this, built.method(), built.uri(), r.statusCode(), r.headers(), r.body(), charsetOf(r));
            java.util.function.Consumer<Page> recorder = RECORDER.get();
            if (recorder != null) {
                recorder.accept(page);
            }
            return page;
        } catch (IOException e) {
            throw new UncheckedIOException("Request failed: " + built.method() + " " + built.uri(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted: " + built.uri(), e);
        }
    }
}
