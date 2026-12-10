package com.legacytonew.bugzooky.support;

import java.net.URI;
import java.util.Optional;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

/** One HTTP response from the app: status, redirect target and body, with the body parsed on demand. */
public final class Page {

    private final WebClient client;
    private final URI uri;
    private final int status;
    private final String location;
    private final String body;
    private Document document;

    Page(WebClient client, URI uri, int status, String location, String body) {
        this.client = client;
        this.uri = uri;
        this.status = status;
        this.location = location;
        this.body = body;
    }

    /** The client that fetched this page, so forms on it are submitted with the same session. */
    WebClient client() { return client; }

    public URI uri() { return uri; }

    public int status() { return status; }

    /** The {@code Location} header of a redirect, without any {@code ;jsessionid=…} part. */
    public Optional<String> location() {
        return Optional.ofNullable(location).map(l -> l.replaceAll(";jsessionid=[^?#]*", ""));
    }

    public String body() { return body; }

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

    /** The only form on the page whose action contains the given text (for example "Login.action"). */
    public StripesForm formFor(String actionContains) {
        return form("form[action*=" + actionContains + "]");
    }

    @Override
    public String toString() {
        return status + " " + uri + location().map(l -> " -> " + l).orElse("");
    }
}
