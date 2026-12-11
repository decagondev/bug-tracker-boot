package com.legacytonew.bugzooky.support;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jsoup.nodes.Element;

/**
 * A form read from a real page and submitted the way a browser would. It carries every field the page
 * rendered, including Stripes' encrypted hidden fields {@code _sourcePage} and {@code __fp}. Stripes
 * needs those to report validation errors, and posts without them fail in ways real users never see
 * (RISK-005).
 *
 * <p>Honours the form's {@code enctype}: {@code multipart/form-data} forms are posted as multipart,
 * with optional file parts.
 */
public final class StripesForm {

    private final WebClient web;
    private final URI action;
    private final boolean multipart;
    private final List<Map.Entry<String, String>> fields = new ArrayList<>();
    private final List<FilePart> files = new ArrayList<>();
    private final List<Element> buttons = new ArrayList<>();

    private StripesForm(WebClient web, URI action, boolean multipart) {
        this.web = web;
        this.action = action;
        this.multipart = multipart;
    }

    static StripesForm from(Page page, String cssSelector) {
        Element form = page.doc().selectFirst(cssSelector);
        if (form == null) {
            throw new AssertionError("No form matching '" + cssSelector + "' on " + page);
        }
        String actionAttr = form.absUrl("action");
        URI action = actionAttr.isEmpty() ? page.uri() : URI.create(actionAttr);
        boolean multipart = "multipart/form-data".equalsIgnoreCase(form.attr("enctype"));
        StripesForm f = new StripesForm(page.client(), action, multipart);
        f.readFields(form);
        return f;
    }

    private void readFields(Element form) {
        for (Element e : form.select("input[name], select[name], textarea[name]")) {
            String name = e.attr("name");
            switch (e.tagName()) {
                case "select":
                    Element selected = e.selectFirst("option[selected]");
                    if (selected == null) {
                        selected = e.selectFirst("option");
                    }
                    if (selected != null) {
                        fields.add(new SimpleEntry<>(name, selected.hasAttr("value") ? selected.attr("value") : selected.text()));
                    }
                    break;
                case "textarea":
                    fields.add(new SimpleEntry<>(name, textareaValue(e)));
                    break;
                default:
                    String type = e.attr("type").toLowerCase();
                    if (type.equals("submit") || type.equals("button") || type.equals("image")) {
                        buttons.add(e);
                    } else if (type.equals("checkbox") || type.equals("radio")) {
                        if (e.hasAttr("checked")) {
                            fields.add(new SimpleEntry<>(name, e.hasAttr("value") ? e.attr("value") : "on"));
                        }
                    } else if (!type.equals("file") && !type.equals("reset")) {
                        fields.add(new SimpleEntry<>(name, e.attr("value")));
                    }
            }
        }
    }

    /**
     * A textarea's value as a browser sees it: the HTML spec drops one line break right after the
     * opening tag, and the legacy JSPs always write one there.
     */
    public static String textareaValue(Element textarea) {
        return textarea.wholeText().replaceFirst("^\\r?\\n", "");
    }

    /** Sets a field to one value, replacing whatever the page rendered (adds it if absent). */
    public StripesForm set(String name, String value) {
        fields.removeIf(f -> f.getKey().equals(name));
        fields.add(new SimpleEntry<>(name, value));
        return this;
    }

    /** Adds another value for a field (for example, several checked checkboxes). */
    public StripesForm add(String name, String value) {
        fields.add(new SimpleEntry<>(name, value));
        return this;
    }

    /** Removes a field entirely, as if it was not on the page. */
    public StripesForm remove(String name) {
        fields.removeIf(f -> f.getKey().equals(name));
        return this;
    }

    /** Attaches a file to a {@code type=file} field (multipart forms only). */
    public StripesForm file(String name, String filename, String contentType, byte[] content) {
        if (!multipart) {
            throw new IllegalStateException("Form posting to " + action + " is not multipart");
        }
        files.add(new FilePart(name, filename, contentType, content));
        return this;
    }

    public String value(String name) {
        return fields.stream().filter(f -> f.getKey().equals(name)).map(Map.Entry::getValue)
                .findFirst().orElse(null);
    }

    /** Submits by clicking the submit button with this {@code name} (Stripes picks the event from it). */
    public Page submit(String buttonName) {
        Element button = buttons.stream().filter(b -> b.attr("name").equals(buttonName)).findFirst()
                .orElseThrow(() -> new AssertionError("No submit button named '" + buttonName + "'; found "
                        + buttons.stream().map(b -> b.attr("name")).collect(Collectors.toList())));
        List<Map.Entry<String, String>> all = new ArrayList<>(fields);
        all.add(new SimpleEntry<>(buttonName, button.attr("value")));
        return multipart ? postMultipart(all) : postUrlEncoded(all);
    }

    /** Submits without naming any button, so Stripes runs the bean's default handler. */
    public Page submitWithoutButton() {
        List<Map.Entry<String, String>> all = new ArrayList<>(fields);
        return multipart ? postMultipart(all) : postUrlEncoded(all);
    }

    /**
     * Submits URL-encoded with one field's value sent exactly as given, not encoded: what a broken or
     * hand-made client sends (a raw {@code %}, for instance). Browsers never do this.
     */
    public Page submitWithRawValue(String buttonName, String name, String rawValue) {
        Element button = buttons.stream().filter(b -> b.attr("name").equals(buttonName)).findFirst()
                .orElseThrow(() -> new AssertionError("No submit button named '" + buttonName + "'"));
        List<Map.Entry<String, String>> all = new ArrayList<>(fields);
        all.removeIf(f -> f.getKey().equals(name));
        all.add(new SimpleEntry<>(buttonName, button.attr("value")));
        String body = all.stream().map(f -> enc(f.getKey()) + "=" + enc(f.getValue())).collect(Collectors.joining("&"))
                + "&" + enc(name) + "=" + rawValue;
        return web.post(action, "application/x-www-form-urlencoded", body.getBytes(StandardCharsets.UTF_8));
    }

    private Page postUrlEncoded(List<Map.Entry<String, String>> all) {
        String body = all.stream()
                .map(f -> enc(f.getKey()) + "=" + enc(f.getValue()))
                .collect(Collectors.joining("&"));
        return web.post(action, "application/x-www-form-urlencoded", body.getBytes(StandardCharsets.UTF_8));
    }

    private Page postMultipart(List<Map.Entry<String, String>> all) {
        String boundary = "----bugzooky-test-" + UUID.randomUUID();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (Map.Entry<String, String> f : all) {
            write(out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + f.getKey() + "\"\r\n\r\n");
            write(out, f.getValue() + "\r\n");
        }
        for (FilePart p : files) {
            write(out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + p.name
                    + "\"; filename=\"" + p.filename + "\"\r\nContent-Type: " + p.contentType + "\r\n\r\n");
            out.writeBytes(p.content);
            write(out, "\r\n");
        }
        write(out, "--" + boundary + "--\r\n");
        return web.post(action, "multipart/form-data; boundary=" + boundary, out.toByteArray());
    }

    private static void write(ByteArrayOutputStream out, String s) {
        out.writeBytes(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static final class FilePart {
        final String name;
        final String filename;
        final String contentType;
        final byte[] content;

        FilePart(String name, String filename, String contentType, byte[] content) {
            this.name = name;
            this.filename = filename;
            this.contentType = contentType;
            this.content = content;
        }
    }
}
