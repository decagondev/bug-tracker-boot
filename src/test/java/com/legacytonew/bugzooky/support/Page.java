package com.legacytonew.bugzooky.support;

import java.net.URI;
import java.net.http.HttpHeaders;
import java.nio.charset.Charset;
import java.util.Optional;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

/** One HTTP response from the app: status, redirect target and body, with the body parsed on demand. */
public final class Page {

    private final WebClient client;
    private final String method;
    private final URI uri;
    private final int status;
    private final HttpHeaders headers;
    private final byte[] bytes;
    private final String body;
    private Document document;

    Page(WebClient client, String method, URI uri, int status, HttpHeaders headers, byte[] bytes, Charset charset) {
        this.client = client;
        this.method = method;
        this.uri = uri;
        this.status = status;
        this.headers = headers;
        this.bytes = bytes;
        this.body = new String(bytes, charset);
    }

    /** The client that fetched this page, so forms on it are submitted with the same session. */
    WebClient client() { return client; }

    /** The request method that fetched this page: GET or POST. */
    public String method() { return method; }

    public URI uri() { return uri; }

    public int status() { return status; }

    /** The {@code Location} header of a redirect, without any {@code ;jsessionid=…} part. */
    public Optional<String> location() {
        return header("Location").map(l -> l.replaceAll(";jsessionid=[^?#]*", ""));
    }

    /** The body decoded with the response's charset (UTF-8 if none is given). */
    public String body() { return body; }

    /** The body exactly as received, for downloads. */
    public byte[] bytes() { return bytes.clone(); }

    public Optional<String> header(String name) { return headers.firstValue(name); }

    /** Every response header, by name. */
    public java.util.Map<String, java.util.List<String>> headers() { return headers.map(); }

    /** The body parsed as HTML, with links and form actions resolved against this page's URL. */
    public Document doc() {
        if (document == null) {
            document = Jsoup.parse(body, uri.toString());
        }
        return document;
    }

    /** The first form on the page matching a CSS selector, ready to fill in and submit. */
    public StripesForm form(String cssSelector) {
        return StripesForm.from(this, cssSelector);
    }

    /**
     * The only form on the page whose action contains the given text (for example "Login.action"), or, for
     * a page's legacy name, whose action is the page's new address (DEV-011, W4.S6), so a test reads the same
     * against the original and against this app.
     */
    public StripesForm formFor(String actionContains) {
        return form(formSelector(actionContains, ""));
    }

    /**
     * A CSS selector for the forms whose action contains the given text or, for a page's legacy name such as
     * "MultiBug.action", whose action is that page's new address (DEV-011), followed by {@code descendant}.
     */
    public static String formSelector(String actionContains, String descendant) {
        String moved = com.legacytonew.bugzooky.web.legacy.LegacyAddresses.MOVED.get("/bugzooky/" + actionContains);
        String tail = descendant.isEmpty() ? "" : " " + descendant;
        return "form[action*=" + actionContains + "]" + tail
                + (moved == null ? "" : ", form[action$=" + moved + "]" + tail + ", form[action*=" + moved + ";]" + tail);
    }

    @Override
    public String toString() {
        return status + " " + uri + location().map(l -> " -> " + l).orElse("");
    }
}
