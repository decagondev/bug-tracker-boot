package com.legacytonew.bugzooky.parity.golden;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.legacytonew.bugzooky.parity.oracle.Normalizer;
import com.legacytonew.bugzooky.support.Page;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * The normalized extract of one response (G3): what it means, not its markup. Status, redirect and
 * a few headers; for an HTML page its title, errors, messages, forms (every field with its value and
 * options), controls outside forms, tables, links and visible text; for anything else the body's length and SHA-256.
 *
 * <p>404 and 5xx responses are compared by status only: their bodies come from the container
 * (truncated on the baseline, BUG-016) and carry no app behaviour.
 */
public final class HttpSnapshot {

    /** Headers that carry behaviour; the rest belong to the container. */
    private static final List<String> HEADERS = List.of("content-type", "content-disposition", "content-language");

    /** Stripes' encrypted hidden fields: their values change on every request. */
    private static final Set<String> ENCRYPTED_FIELDS = Set.of("_sourcePage", "__fp");
    /** Spring Security's CSRF token field (DEV-005, W4.S5): a new value on every page. */
    private static final String CSRF_FIELD = "_csrf";

    /** DEV-036 (W5.S5): an edit form's hidden version field, which counts the scenario's saves. */
    private static final java.util.regex.Pattern VERSION_FIELD = java.util.regex.Pattern.compile("bugs?(\\[\\d+\\])?\\.version");

    /** Visible text longer than this is recorded as length, hash and start (source files). */
    private static final int MAX_TEXT = 3000;

    private static final JsonNodeFactory JSON = JsonNodeFactory.instance;

    private HttpSnapshot() { }

    /** The request (who, method, path) and the response extract, normalized. */
    public static ObjectNode of(GoldenExchange exchange, Page page, Normalizer normalizer) {
        ObjectNode out = JSON.objectNode();
        ObjectNode request = out.putObject("request");
        request.put("as", exchange.as().orElse(null));
        request.put("method", page.method());
        request.put("path", page.uri().getRawPath() + (page.uri().getRawQuery() == null ? "" : "?" + page.uri().getRawQuery()));
        out.set("response", response(page));
        normalize(out, normalizer);
        return out;
    }

    private static ObjectNode response(Page page) {
        ObjectNode r = JSON.objectNode();
        r.put("status", page.status());
        if (page.status() == 404 || page.status() >= 500) {
            return r;
        }
        r.put("redirect", page.status() >= 300 && page.status() < 400
                ? page.header("Location").map(l -> l.replaceFirst("^https?://[^/]+", "")).orElse(null) : null);
        ObjectNode headers = r.putObject("headers");
        Map<String, List<String>> all = page.headers();
        for (String name : HEADERS) {
            all.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(name)).findFirst()
                    .ifPresent(e -> headers.put(name, contentValue(String.join(", ", e.getValue()))));
        }
        if (page.status() >= 300 && page.status() < 400) {
            return r;
        }
        String type = page.header("Content-Type").orElse("");
        if (type.toLowerCase(Locale.ROOT).contains("html")) {
            r.set("page", page(page.doc()));
        } else {
            ObjectNode body = r.putObject("body");
            body.put("length", page.bytes().length);
            body.put("sha256", sha256(page.bytes()));
        }
        return r;
    }

    /** "text/html; charset=UTF-8" and "text/html;charset=utf-8" are the same header. */
    private static String contentValue(String value) {
        String v = value.replaceAll("\\s*;\\s*", ";");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)charset=([\\w-]+)").matcher(v);
        return m.find() ? m.replaceAll("charset=" + m.group(1).toUpperCase(Locale.ROOT)) : v;
    }

    private static ObjectNode page(Document doc) {
        ObjectNode p = JSON.objectNode();
        p.put("title", doc.title());
        Element login = doc.getElementById("loginInfo");
        p.put("loginInfo", login == null ? null : login.text());
        p.set("errors", texts(doc.select("div:containsOwn(Please fix the following errors:) + ol > li")));
        p.set("fieldErrors", texts(doc.select("span[style*=#b72222]")));
        ArrayNode flagged = JSON.arrayNode();
        doc.select("[name].error").stream().map(e -> e.attr("name")).distinct()
                .forEach(flagged::add);
        p.set("flaggedFields", flagged);
        p.set("messages", texts(doc.select("ul.messages > li")));
        ArrayNode forms = p.putArray("forms");
        for (Element form : doc.select("form")) {
            forms.add(form(form));
        }
        // Controls outside any form, such as the footer's source-file menu (BHV-045, BUG-018).
        ArrayNode controls = p.putArray("controlsOutsideForms");
        for (Element e : doc.select("input, select, textarea")) {
            if (e.closest("form") == null) {
                controls.add(field(e));
            }
        }
        ArrayNode tables = p.putArray("tables");
        for (Element table : doc.select("table")) {
            ArrayNode rows = JSON.arrayNode();
            for (Element tr : table.select("> tr, > thead > tr, > tbody > tr")) {
                rows.add(String.join(" | ", tr.select("> td, > th").eachText()));
            }
            tables.add(rows);
        }
        ArrayNode links = p.putArray("links");
        for (Element a : doc.select("a[href]")) {
            links.add(a.text() + " -> " + a.attr("href"));
        }
        Element content = doc.getElementById("pageContent");
        String text = (content != null ? content : doc.body()).text();
        if (text.length() <= MAX_TEXT) {
            p.put("text", text);
        } else {
            ObjectNode t = p.putObject("text");
            t.put("length", text.length());
            t.put("sha256", sha256(text.getBytes(StandardCharsets.UTF_8)));
            t.put("start", text.substring(0, 200));
        }
        return p;
    }

    private static ObjectNode form(Element form) {
        ObjectNode f = JSON.objectNode();
        f.put("action", form.attr("action"));
        f.put("method", form.attr("method").toLowerCase(Locale.ROOT));
        if (!form.attr("enctype").isEmpty()) {
            f.put("enctype", form.attr("enctype"));
        }
        ArrayNode fields = f.putArray("fields");
        for (Element e : form.select("input[name], select[name], textarea[name], button[name]")) {
            fields.add(field(e));
        }
        return f;
    }

    /** One line per field: "name (type) = value", plus [checked] or the options. */
    private static String field(Element e) {
        String name = e.attr("name").isEmpty() ? "(" + e.id() + ")" : e.attr("name");
        switch (e.tagName()) {
            case "select": {
                Element selected = e.selectFirst("option[selected]");
                String options = String.join(" | ", e.select("option").stream()
                        .map(o -> o.attr("value") + "=" + o.text()).toList());
                return name + " (select" + (e.hasAttr("multiple") ? " multiple" : "") + ") = "
                        + (selected == null ? "<none>" : selected.attr("value")) + "; options: " + options;
            }
            case "textarea":
                return name + " (textarea) = " + e.wholeText();
            default: {
                String type = e.attr("type").isEmpty() ? "text" : e.attr("type").toLowerCase(Locale.ROOT);
                if (type.equals("file")) {
                    return name + " (file)";
                }
                String value = ENCRYPTED_FIELDS.contains(name) ? Normalizer.ENCRYPTED
                        : CSRF_FIELD.equals(name) ? Normalizer.TOKEN
                        : VERSION_FIELD.matcher(name).matches() ? Normalizer.VERSION : e.attr("value");
                boolean checkable = type.equals("checkbox") || type.equals("radio");
                return name + " (" + type + ") = " + value + (checkable && e.hasAttr("checked") ? " [checked]" : "");
            }
        }
    }

    private static ArrayNode texts(List<Element> elements) {
        ArrayNode out = JSON.arrayNode();
        elements.forEach(e -> out.add(e.text()));
        return out;
    }

    /** Applies the normalizer to every string in the tree. */
    private static void normalize(JsonNode node, Normalizer normalizer) {
        if (node instanceof ObjectNode o) {
            Iterator<Map.Entry<String, JsonNode>> it = o.fields();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> e = it.next();
                if (e.getValue().isTextual()) {
                    e.setValue(TextNode.valueOf(normalizer.normalize(e.getValue().asText())));
                } else {
                    normalize(e.getValue(), normalizer);
                }
            }
        } else if (node instanceof ArrayNode a) {
            for (int i = 0; i < a.size(); i++) {
                if (a.get(i).isTextual()) {
                    a.set(i, TextNode.valueOf(normalizer.normalize(a.get(i).asText())));
                } else {
                    normalize(a.get(i), normalizer);
                }
            }
        }
    }

    static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
