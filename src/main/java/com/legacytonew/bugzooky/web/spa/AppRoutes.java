package com.legacytonew.bugzooky.web.spa;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The addresses the pages had, and the React app's screen for each (W9.S2). The pages handed over a route
 * at a time behind {@code bugzooky.ui.app-routes}; since W9.S4 they are deleted, every route has moved and
 * the property is gone. A browser reading one of these addresses is sent to the app's screen
 * ({@link AppRoutesFilter}), so links and bookmarks to the pages keep working.
 */
final class AppRoutes {

    /** The pages' addresses: login, registration, the list, the bug form (new or by id), bulk, admin. */
    private static final List<Pattern> PAGES = List.of(Pattern.compile("/login"), Pattern.compile("/register"),
            Pattern.compile("/bugs"), Pattern.compile("/bugs/[^/]+"), Pattern.compile("/admin/(components|people)"));

    /** The pages' second address for the add form; the app has one. */
    private static final String FORM = "/bugs/form";
    private static final String NEW = "/bugs/new";

    private AppRoutes() {
    }

    /** The app's screen for one of the pages' addresses (from the context root); empty for any other address. */
    static Optional<String> appScreenFor(String page) {
        if (PAGES.stream().noneMatch(p -> p.matcher(page).matches())) {
            return Optional.empty();
        }
        return Optional.of(SpaHosting.PATH + (FORM.equals(page) ? NEW : page));
    }
}
