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

    /** DEV-021: JSPs replaced by Spring pages, gone from the source viewer's list and "View this JSP". */
    static final List<String> MOVED_JSPS = List.of("/bugzooky/BugList.jsp", "/bugzooky/AddEditBug.jsp",
            "/bugzooky/BulkAddEditBugs.jsp");
    private static final String OPTIONS = "options: ";

    public static final List<Change> ALL = List.of(
            new Change("DEV-017", "the header link \"" + DEAD_EXAMPLES_LINK + "\" is removed",
                    snapshot -> removeLink(snapshot, DEAD_EXAMPLES_LINK)),
            new Change("DEV-021", "the JSPs replaced by Spring pages (" + String.join(", ", MOVED_JSPS)
                    + ") leave the source viewer's list, and their pages have no \"View this JSP\" link",
                    snapshot -> MOVED_JSPS.stream().map(jsp -> removeMovedJsp(snapshot, jsp))
                            .reduce(false, Boolean::logicalOr)));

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

    /** Removes a moved JSP's "View this JSP" link and its source viewer option; true if either was there. */
    static boolean removeMovedJsp(ObjectNode snapshot, String jsp) {
        boolean changed = false;
        JsonNode links = snapshot.path("response").path("page").path("links");
        if (links instanceof ArrayNode array) {
            for (int i = array.size() - 1; i >= 0; i--) {
                String link = array.get(i).asText();
                if (link.startsWith("View this JSP -> ") && link.endsWith(jsp)) {
                    array.remove(i);
                    changed = true;
                }
            }
        }
        JsonNode controls = snapshot.path("response").path("page").path("controlsOutsideForms");
        if (controls instanceof ArrayNode array) {
            for (int i = 0; i < array.size(); i++) {
                String without = withoutOption(array.get(i).asText(), jsp);
                if (!without.equals(array.get(i).asText())) {
                    array.set(i, TextNode.valueOf(without));
                    changed = true;
                }
            }
        }
        return changed;
    }

    /** A recorded select ("... options: url=text | url=text") without the option for that JSP. */
    static String withoutOption(String control, String jsp) {
        int start = control.indexOf(OPTIONS);
        if (start < 0) {
            return control;
        }
        String head = control.substring(0, start + OPTIONS.length());
        List<String> kept = Arrays.stream(control.substring(head.length()).split(" \\| "))
                .filter(option -> !option.endsWith("=" + jsp)).toList();
        return head + String.join(" | ", kept);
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
