package com.legacytonew.bugzooky.parity.golden;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.WebClient;

/**
 * One golden-master exchange: an HTTP request against a freshly seeded app whose normalized response
 * is recorded once from {@code baseline/wave-0} and compared on every later build (G3).
 *
 * <p>{@link #does} may make setup requests first; only the page it returns is recorded.
 */
public final class GoldenExchange {

    private final String slug;
    private final String title;
    private final List<String> behaviours = new ArrayList<>();
    private Optional<String> as = Optional.empty();
    private boolean mutates;
    private Optional<String> baselineGap = Optional.empty();
    private Optional<String> deviation = Optional.empty();
    private Function<WebClient, Page> request;

    private GoldenExchange(String behaviour, String slug, String title) {
        this.behaviours.add(behaviour);
        this.slug = slug;
        this.title = title;
    }

    /** A new exchange for {@code behaviour}, saved as {@code golden/http/<behaviour>-<slug>.json}. */
    public static GoldenExchange exchange(String behaviour, String slug, String title) {
        return new GoldenExchange(behaviour, slug, title);
    }

    /** Logged in as this seed user before the request. */
    public GoldenExchange as(String username) {
        this.as = Optional.of(username);
        return this;
    }

    public GoldenExchange alsoCovers(String... more) {
        behaviours.addAll(List.of(more));
        return this;
    }

    /** Changes the app's data, so the next exchange needs a fresh seed (a restart on the baseline). */
    public GoldenExchange mutates() {
        this.mutates = true;
        return this;
    }

    /**
     * The baseline can't serve this exchange (for example BUG-021: no JavaMail on wave 0), so it is
     * recorded from HEAD instead, and the file says so.
     */
    public GoldenExchange baselineGap(String reason) {
        this.baselineGap = Optional.of(reason);
        return this;
    }

    /**
     * The response deliberately differs from the baseline because of an implemented deviation (for
     * example DEV-001: login errors are shown). Recorded from HEAD; the baseline comparison skips it.
     */
    public GoldenExchange deviation(String deviationId) {
        if (deviationId == null || !deviationId.matches("DEV-\\d{3}")) {
            throw new IllegalArgumentException("Not a deviation id (DEV-nnn): " + deviationId);
        }
        this.deviation = Optional.of(deviationId);
        return this;
    }

    public GoldenExchange does(Function<WebClient, Page> request) {
        this.request = request;
        return this;
    }

    /** "BHV-019-bulk-edit-without-selection". */
    public String id() { return behaviours.get(0) + "-" + slug; }

    public String title() { return title; }

    public List<String> behaviours() { return List.copyOf(behaviours); }

    public Optional<String> as() { return as; }

    public boolean isMutating() { return mutates; }

    public Optional<String> baselineGap() { return baselineGap; }

    public Optional<String> deviation() { return deviation; }

    public Page perform(WebClient web) {
        return Objects.requireNonNull(request, "no request for " + id()).apply(web);
    }

    @Override
    public String toString() { return id() + " " + title; }
}
