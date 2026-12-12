package com.legacytonew.bugzooky.parity.golden;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;

/**
 * Implemented deviations that change a small part of almost every page, such as the shared header.
 *
 * <p>Marking each affected exchange with {@link GoldenExchange#deviation} would skip it entirely in the
 * baseline comparison, and lose the check on everything else the page shows. Instead, a snapshot of the
 * original app gets each change applied before it is compared, so it is checked as if the deviation
 * had been made there too. Each change is narrow: it removes or rewrites exactly what the deviation
 * says, and fails if a page doesn't look the way the change expects.
 */
public final class SiteWideDeviations {

    /** One deviation's change to a snapshot of the original app. */
    public record Change(String deviation, String description, Predicate<ObjectNode> applyTo) {
    }

    /** DEV-017 (BUG-005): the header's dead link to the examples index is gone. */
    static final String DEAD_EXAMPLES_LINK = "<< Back To Examples Index -> ../index.html";

    /**
     * DEV-003 (W3.S12): the footer's "View this JSP" link and its source-file menu, whose options all open
     * the viewer. Until then DEV-021 removed only the JSPs replaced by Spring pages from both.
     */
    static final String VIEW_THIS_JSP = "View this JSP -> ";
    static final String SOURCE_MENU = "() (select) = <none>; options: ";
    static final String VIEWER = "/bugzooky/view";
    /** DEV-031 (W3.S13): step one's values, which the wizard wrote into step two's form as hidden fields. */
    static final List<String> STEP_ONE_COPIES = List.of("user.username (hidden)", "user.firstName (hidden)",
            "user.lastName (hidden)");

    /** DEV-009: the people form's header row, and its text, before the Password column. */
    static final String PEOPLE_HEADER = "ID | Username | First Name | Last Name | Email";
    private static final String PEOPLE_HEADER_TEXT = "ID Username First Name Last Name Email";
    private static final java.util.regex.Pattern ROW_FIELD = java.util.regex.Pattern.compile("(people\\[\\d+\\])(\\.email)? \\(.*");

    public static final List<Change> ALL = List.of(
            new Change("DEV-017", "the header link \"" + DEAD_EXAMPLES_LINK + "\" is removed",
                    snapshot -> removeLink(snapshot, DEAD_EXAMPLES_LINK)),
            new Change("DEV-003", "the footer's \"View this JSP\" link and source-file menu are removed",
                    SiteWideDeviations::removeSourceViewer),
            new Change("DEV-009", "the people form has a Password column, with a password box on each new row",
                    SiteWideDeviations::addPasswordColumn),
            new Change("DEV-031", "registration's step two carries no hidden copy of step one's fields",
                    SiteWideDeviations::removeStepOneCopies),
            new Change("DEV-005", "every form that posts carries a CSRF token as its first field",
                    SiteWideDeviations::addCsrfToken),
            new Change("DEV-036", "an edit form carries each stored bug's version after its id",
                    SiteWideDeviations::addVersionFields),
            new Change("DEV-011", "the pages are at their new addresses, in links, forms, redirects and login targets",
                    SiteWideDeviations::moveAllAddresses));

    /** DEV-005 (W4.S5): the hidden field Spring Security's form support writes first in a posting form. */
    static final String CSRF_FIELD = "_csrf (hidden) = " + com.legacytonew.bugzooky.parity.oracle.Normalizer.TOKEN;

    private SiteWideDeviations() {
    }

    /**
     * Applies every change to a snapshot of the original app, in place.
     *
     * @return the deviations that changed something
     */
    public static List<String> applyToBaseline(ObjectNode snapshot) {
        return ALL.stream().filter(c -> c.applyTo().test(snapshot)).map(Change::deviation).toList();
    }

    /** Removes the footer's "View this JSP" link and its source-file menu; true if either was there. */
    static boolean removeSourceViewer(ObjectNode snapshot) {
        boolean changed = false;
        JsonNode page = snapshot.path("response").path("page");
        if (page.path("links") instanceof ArrayNode links) {
            for (int i = links.size() - 1; i >= 0; i--) {
                String link = links.get(i).asText();
                if (link.startsWith(VIEW_THIS_JSP) && link.contains(VIEWER)) {
                    links.remove(i);
                    changed = true;
                }
            }
        }
        if (page.path("controlsOutsideForms") instanceof ArrayNode controls) {
            for (int i = controls.size() - 1; i >= 0; i--) {
                if (isSourceMenu(controls.get(i).asText())) {
                    controls.remove(i);
                    changed = true;
                }
            }
        }
        return changed;
    }

    /** The recorded footer menu: an unnamed select whose every option opens the source viewer. */
    static boolean isSourceMenu(String control) {
        if (!control.startsWith(SOURCE_MENU)) {
            return false;
        }
        String[] options = control.substring(SOURCE_MENU.length()).split(" \\| ");
        return Arrays.stream(options).allMatch(option -> option.contains(VIEWER));
    }

    /**
     * DEV-009: the people form's header gains "Password", and each new row (one with no hidden id) a password
     * box after its email; true if the page has the people form.
     */
    static boolean addPasswordColumn(ObjectNode snapshot) {
        JsonNode page = snapshot.path("response").path("page");
        boolean changed = false;
        for (JsonNode form : page.path("forms")) {
            if (!form.path("action").asText().endsWith("/AdministerPeople.action") || !(form.path("fields") instanceof ArrayNode fields)) {
                continue;
            }
            java.util.Set<String> withId = new java.util.HashSet<>();
            for (JsonNode field : fields) {
                java.util.regex.Matcher m = ROW_FIELD.matcher(field.asText());
                if (m.matches() && m.group(2) == null && field.asText().startsWith(m.group(1) + " (hidden)")) {
                    withId.add(m.group(1));
                }
            }
            for (int i = fields.size() - 1; i >= 0; i--) {
                java.util.regex.Matcher m = ROW_FIELD.matcher(fields.get(i).asText());
                if (m.matches() && m.group(2) != null && !withId.contains(m.group(1))) {
                    fields.insert(i + 1, m.group(1) + ".password (password) = ");
                    changed = true;
                }
            }
        }
        if (page.path("tables") instanceof ArrayNode tables) {
            for (JsonNode table : tables) {
                if (table instanceof ArrayNode rows) {
                    for (int i = 0; i < rows.size(); i++) {
                        if (rows.get(i).asText().equals(PEOPLE_HEADER)) {
                            rows.set(i, TextNode.valueOf(PEOPLE_HEADER + " | Password"));
                        }
                    }
                }
            }
        }
        String text = page.path("text").asText();
        if (changed && text.contains(PEOPLE_HEADER_TEXT + " ")) {
            ((ObjectNode) page).put("text", text.replace(PEOPLE_HEADER_TEXT + " ", PEOPLE_HEADER_TEXT + " Password "));
        }
        return changed;
    }

    /** Removes the hidden step-one fields from a step-two registration form; true if any were there. */
    static boolean removeStepOneCopies(ObjectNode snapshot) {
        boolean changed = false;
        for (JsonNode form : snapshot.path("response").path("page").path("forms")) {
            if (!form.path("action").asText().endsWith("/Register.action") || !(form.path("fields") instanceof ArrayNode fields)
                    || !form.path("fields").toString().contains("\"register (submit)")) {
                continue;
            }
            for (int i = fields.size() - 1; i >= 0; i--) {
                String field = fields.get(i).asText();
                if (STEP_ONE_COPIES.stream().anyMatch(copy -> field.startsWith(copy + " = "))) {
                    fields.remove(i);
                    changed = true;
                }
            }
        }
        return changed;
    }

    /** Adds the CSRF token field first to every form that posts; true if any form got one. */
    static boolean addCsrfToken(ObjectNode snapshot) {
        boolean changed = false;
        for (JsonNode form : snapshot.path("response").path("page").path("forms")) {
            if ("post".equalsIgnoreCase(form.path("method").asText()) && form.path("fields") instanceof ArrayNode fields
                    && !fields.toString().contains("\"_csrf (hidden)")) {
                fields.insert(0, CSRF_FIELD);
                changed = true;
            }
        }
        return changed;
    }

    /** DEV-036 (W5.S5): a stored bug's id field, on the single form or a bulk row. */
    private static final java.util.regex.Pattern BUG_ID_FIELD = java.util.regex.Pattern.compile(
            "^(bug|bugs\\[\\d+\\]) \\(hidden\\) = \\d+$");

    /** Adds the hidden version field after every stored bug's id field in a posting form; true if any. */
    static boolean addVersionFields(ObjectNode snapshot) {
        boolean changed = false;
        for (JsonNode form : snapshot.path("response").path("page").path("forms")) {
            if ("post".equalsIgnoreCase(form.path("method").asText()) && form.path("fields") instanceof ArrayNode fields
                    && !fields.toString().contains(".version (hidden)")) {
                for (int i = fields.size() - 1; i >= 0; i--) {
                    java.util.regex.Matcher m = BUG_ID_FIELD.matcher(fields.get(i).asText());
                    if (m.matches()) {
                        fields.insert(i + 1, m.group(1) + ".version (hidden) = "
                                + com.legacytonew.bugzooky.parity.oracle.Normalizer.VERSION);
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    /** A page address of the original, as in {@code /examples/bugzooky/BugList.action;jsessionid=…?…}. */
    private static final java.util.regex.Pattern LEGACY_ADDRESS = java.util.regex.Pattern.compile(
            "/examples(/bugzooky/[A-Za-z]+\\.action)(;jsessionid=[^?#\"\\s]*)?(?:\\?([^#\"\\s]*))?");

    /**
     * DEV-011 (W4.S6): every page address of the original in {@code text} written as the page's new one, as
     * a GET to it would be sent on ({@code LegacyAddresses}); an address that names no page is left alone.
     */
    public static String moveAddresses(String text) {
        return moveAddresses(text, true);
    }

    /** As {@link #moveAddresses(String)}, for a post when {@code read} is false (a form's action). */
    static String moveAddresses(String text, boolean read) {
        java.util.regex.Matcher m = LEGACY_ADDRESS.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String moved = com.legacytonew.bugzooky.web.legacy.LegacyAddresses.MOVED.containsKey(m.group(1))
                    ? "/examples" + com.legacytonew.bugzooky.web.legacy.LegacyAddresses.newAddress(m.group(1), m.group(3), read)
                    : m.group();
            if (m.group(2) != null && !moved.equals(m.group())) {
                int query = moved.indexOf('?');
                moved = query < 0 ? moved + m.group(2) : moved.substring(0, query) + m.group(2) + moved.substring(query);
            }
            m.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(moved));
        }
        return m.appendTail(out).toString();
    }

    /** A login page's target, as the login redirect writes it: the path and query, URL-encoded. */
    private static final java.util.regex.Pattern TARGET = java.util.regex.Pattern.compile("(targetUrl=)([^&#\"\\s]*)");

    /** DEV-011: {@link #moveAddresses} on every text in the snapshot, the login targets too; true if any moved. */
    static boolean moveAllAddresses(ObjectNode snapshot) {
        boolean changed = false;
        // A posted request went to the form's action, which is where a post is sent on.
        if (snapshot.path("request") instanceof ObjectNode request && request.path("path").isTextual()) {
            boolean read = List.of("GET", "HEAD").contains(request.path("method").asText());
            String moved = moveAddresses(request.path("path").asText(), read);
            changed = !moved.equals(request.path("path").asText());
            request.put("path", moved);
        }
        return moveIn(snapshot) | changed;
    }

    private static boolean moveIn(JsonNode node) {
        boolean changed = false;
        if (node instanceof ObjectNode object) {
            for (var e : (Iterable<java.util.Map.Entry<String, JsonNode>>) object::fields) {
                if (e.getValue().isTextual()) {
                    String moved = moveTargets(moveAddresses(e.getValue().asText(), !"action".equals(e.getKey())));
                    if (!moved.equals(e.getValue().asText())) {
                        e.setValue(com.fasterxml.jackson.databind.node.TextNode.valueOf(moved));
                        changed = true;
                    }
                } else {
                    changed |= moveIn(e.getValue());
                }
            }
        } else if (node instanceof ArrayNode array) {
            for (int i = 0; i < array.size(); i++) {
                if (array.get(i).isTextual()) {
                    String moved = moveTargets(moveAddresses(array.get(i).asText()));
                    if (!moved.equals(array.get(i).asText())) {
                        array.set(i, com.fasterxml.jackson.databind.node.TextNode.valueOf(moved));
                        changed = true;
                    }
                } else {
                    changed |= moveIn(array.get(i));
                }
            }
        }
        return changed;
    }

    /** The legacy page a login target names, as its new address, encoded as the login redirect encodes it. */
    static String moveTargets(String text) {
        java.util.regex.Matcher m = TARGET.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String target = java.net.URLDecoder.decode(m.group(2), java.nio.charset.StandardCharsets.UTF_8);
            int query = target.indexOf('?');
            String path = query < 0 ? target : target.substring(0, query);
            String moved = com.legacytonew.bugzooky.web.legacy.LegacyAddresses.MOVED.containsKey(path)
                    ? m.group(1) + java.net.URLEncoder.encode(com.legacytonew.bugzooky.web.legacy.LegacyAddresses.newAddress(
                            path, query < 0 ? null : target.substring(query + 1), true), java.nio.charset.StandardCharsets.UTF_8)
                    : m.group();
            m.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(moved));
        }
        return m.appendTail(out).toString();
    }

    /** Removes one entry from the page's links; true if it was there. */
    static boolean removeLink(ObjectNode snapshot, String link) {
        JsonNode links = snapshot.path("response").path("page").path("links");
        if (!(links instanceof ArrayNode array)) {
            return false;
        }
        for (int i = 0; i < array.size(); i++) {
            if (array.get(i).asText().equals(link)) {
                array.remove(i);
                return true;
            }
        }
        return false;
    }
}
