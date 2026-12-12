package com.legacytonew.bugzooky.parity.golden;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.legacytonew.bugzooky.parity.oracle.GoldenSeed;
import com.legacytonew.bugzooky.parity.oracle.Normalizer;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.WebClient;

/**
 * Runs exchanges against one app and checks them against the golden files, or records them with
 * {@code -Dgolden.update=true}.
 */
public final class GoldenRun {

    /** The app under test, and how to bring it back to the seed. */
    public interface Target {
        URI contextRoot();

        /** Where a file recorded from this target says it came from. */
        String name();

        void reset();

        /** True when resetting is cheap (the reset hook), so every exchange gets a fresh seed. */
        boolean resetsCheaply();
    }

    public static final boolean UPDATE = Boolean.getBoolean("golden.update");

    private final Target target;
    private final GoldenStore store;
    private boolean dirty = true;
    /** The site-wide deviations applied to the last snapshot of the baseline. */
    private List<String> applied = List.of();

    public GoldenRun(Target target, GoldenStore store) {
        this.target = target;
        this.store = store;
    }

    /** The normalized snapshot of this exchange on a freshly seeded app. */
    public ObjectNode snapshot(GoldenExchange exchange) {
        if (dirty || target.resetsCheaply()) {
            target.reset();
        }
        dirty = true; // until the exchange is known to have finished cleanly
        // The exchanges open the original's addresses; this app sends them on (DEV-011), as to a browser.
        WebClient web = new WebClient(target.contextRoot()).followingMovedAddresses();
        exchange.as().ifPresent(user -> login(web, user));
        Page page = exchange.perform(web);
        ObjectNode snapshot = HttpSnapshot.of(exchange, page, Normalizer.standard());
        dirty = exchange.isMutating();
        applied = isBaseline() ? SiteWideDeviations.applyToBaseline(snapshot) : List.of();
        return snapshot;
    }

    /** Compares with the golden file; with {@code -Dgolden.update=true} rewrites it when different. */
    public void check(GoldenExchange exchange) {
        ObjectNode actual = snapshot(exchange);
        Optional<ObjectNode> expected = store.read(exchange);
        boolean same = expected.map(GoldenStore::comparable).map(actual::equals).orElse(false);
        if (same) {
            return;
        }
        if (UPDATE) {
            boolean head = !isBaseline();
            String from = exchange.deviation().filter(dev -> head)
                    .map(dev -> target.name() + " (deviates from baseline/wave-0: " + dev + ")")
                    .or(() -> exchange.baselineGap().filter(gap -> head)
                            .map(gap -> target.name() + " (baseline/wave-0 can't serve it: " + gap + ")"))
                    .orElse(target.name() + (applied.isEmpty() ? "" : " (with " + String.join(", ", applied) + " applied)"));
            store.write(exchange, actual, from);
            System.out.println("GOLDEN UPDATED " + store.file(exchange) + " from " + from);
            return;
        }
        if (expected.isEmpty()) {
            fail("No golden file " + store.file(exchange) + ". Record it from the baseline (quality-strategy G3).");
        }
        assertThat(GoldenStore.pretty(actual)).as("%s (%s)", exchange, store.file(exchange))
                .isEqualTo(GoldenStore.pretty(GoldenStore.comparable(expected.get())));
    }

    private boolean isBaseline() {
        return target.name().startsWith("baseline");
    }

    /** Logs a seed user in through the login form. */
    public static void login(WebClient web, String username) {
        Page done = web.get("/bugzooky/Login.action").formFor("Login.action").set("username", username)
                .set("password", GoldenSeed.load().person(username).password()).submit("login");
        assertThat(done.status()).as("login as %s", username).isEqualTo(302);
    }
}
