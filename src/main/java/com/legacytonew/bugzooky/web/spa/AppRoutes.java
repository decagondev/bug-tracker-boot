package com.legacytonew.bugzooky.web.spa;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Which of the pages have handed over to the React app (W9.S2, US-22). {@code bugzooky.ui.app-routes} lists
 * the routes that have moved, by name and separated by commas; {@code all} is every one, and blank or
 * {@code none} is none, the default. A browser reading one of a moved route's pages is sent to the app's
 * screen for it ({@link AppRoutesFilter}); the others keep their pages, so the switch is made, and undone,
 * a route at a time.
 */
final class AppRoutes {

    /** A route: the pages' addresses for it, and the app's screen each one becomes. */
    enum Route {
        LOGIN("/login"),
        REGISTER("/register"),
        BUGS("/bugs"),
        /** The bug form: adding, by either of the pages' addresses for it, and one bug by its id. */
        BUG("/bugs/(?!bulk$)[^/]+"),
        BULK("/bugs/bulk"),
        ADMIN("/admin/(components|people)");

        private final Pattern pages;

        Route(String pages) {
            this.pages = Pattern.compile(pages);
        }

        String flag() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The pages' second address for the add form; the app has one. */
    private static final String FORM = "/bugs/form";
    private static final String NEW = "/bugs/new";

    private final Set<Route> moved;

    private AppRoutes(Set<Route> moved) {
        this.moved = moved;
    }

    /** The routes a property value names; a name that is no route is refused, so a typing error isn't silent. */
    static AppRoutes of(String property) {
        String value = property == null ? "" : property.trim();
        if (value.isEmpty() || value.equals("none")) {
            return new AppRoutes(EnumSet.noneOf(Route.class));
        }
        if (value.equals("all")) {
            return new AppRoutes(EnumSet.allOf(Route.class));
        }
        Set<Route> named = EnumSet.noneOf(Route.class);
        for (String name : value.split(",")) {
            named.add(Arrays.stream(Route.values()).filter(r -> r.flag().equals(name.trim())).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("bugzooky.ui.app-routes names \"" + name.trim()
                            + "\", which is no route: use all, none, or any of " + Arrays.stream(Route.values())
                                    .map(Route::flag).collect(Collectors.joining(", ")))));
        }
        return new AppRoutes(named);
    }

    Set<Route> moved() {
        return moved;
    }

    /** The app's screen for a page's address (from the context root), if the page's route has moved. */
    Optional<String> appScreenFor(String page) {
        for (Route route : moved) {
            Matcher matcher = route.pages.matcher(page);
            if (matcher.matches()) {
                return Optional.of(SpaHosting.PATH + (FORM.equals(page) ? NEW : page));
            }
        }
        return Optional.empty();
    }
}
