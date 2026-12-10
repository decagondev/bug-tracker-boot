package com.legacytonew.bugzooky.parity.golden;

import java.util.List;
import java.util.function.Predicate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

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

    public static final List<Change> ALL = List.of(
            new Change("DEV-017", "the header link \"" + DEAD_EXAMPLES_LINK + "\" is removed",
                    snapshot -> removeLink(snapshot, DEAD_EXAMPLES_LINK)));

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
