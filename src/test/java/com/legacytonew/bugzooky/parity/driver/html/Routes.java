package com.legacytonew.bugzooky.parity.driver.html;

import com.legacytonew.bugzooky.parity.driver.Screen;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.util.UriUtils;

/**
 * Where an app keeps its pages (W4.S7): the HTML driver opens a screen, a bug or a scenario's address
 * through its target's table, so a scenario names a page once, as the original addressed it, and runs
 * against an app that moved it (DEV-011, ADR-013) without depending on that app's redirects. Written out
 * here rather than read from the app, so the app's own mapping ({@code LegacyAddresses}) is checked
 * against it ({@code RoutesTest}), not trusted.
 */
public final class Routes {

    /** The original's addresses, as Stripes bound them: {@code /bugzooky/BugList.action} and so on. */
    public static final Routes ORIGINAL = new Routes("original", Map.of(), false);

    /** This app's addresses since W4.S6. */
    public static final Routes CLEAN = new Routes("clean", clean(), true);

    private static Map<String, String> clean() {
        Map<String, String> moved = new LinkedHashMap<>();
        moved.put("/bugzooky/BugList.action", "/bugs");
        moved.put("/bugzooky/SingleBug.action", "/bugs/new");
        moved.put("/bugzooky/MultiBug.action", "/bugs/bulk");
        moved.put("/bugzooky/AdministerComponents.action", "/admin/components");
        moved.put("/bugzooky/AdministerPeople.action", "/admin/people");
        moved.put("/bugzooky/Login.action", "/login");
        moved.put("/bugzooky/Logout.action", "/logout");
        moved.put("/bugzooky/Register.action", "/register");
        return Map.copyOf(moved);
    }

    private static final Map<Screen, String> PAGES = Map.of(
            Screen.LOGIN, "/bugzooky/Login.action",
            Screen.REGISTER, "/bugzooky/Register.action",
            Screen.BUG_LIST, "/bugzooky/BugList.action",
            Screen.BUG_FORM, "/bugzooky/SingleBug.action",
            Screen.BULK_FORM, "/bugzooky/MultiBug.action",
            Screen.ADMIN, "/bugzooky/AdministerComponents.action",
            Screen.EXIT, "/bugzooky/Logout.action"); // opening it logs out

    private static final String BUG_FORM = "/bugzooky/SingleBug.action";

    private final String name;
    private final Map<String, String> moved;
    private final boolean bugInPath;

    private Routes(String name, Map<String, String> moved, boolean bugInPath) {
        this.name = name;
        this.moved = moved;
        this.bugInPath = bugInPath;
    }

    /** The original's page addresses this table moves, each to its new one; empty for the original. */
    public Map<String, String> moved() {
        return moved;
    }

    /** The address that opens {@code screen}; null when no page opens it directly. */
    public String page(Screen screen) {
        String original = PAGES.get(screen);
        return original == null ? null : address(original);
    }

    /** The form for the bug typed as {@code typedId} (any text, as a person might type it). */
    public String bug(String typedId) {
        return address(BUG_FORM + "?bug=" + java.net.URLEncoder.encode(typedId, StandardCharsets.UTF_8));
    }

    /**
     * The address for {@code original}, an address of the original's from the context root with any query,
     * opened with a GET: the page's new address with the same query, the bug form's first {@code bug}
     * moved into its path. An address no page had is kept.
     */
    public String address(String original) {
        int q = original.indexOf('?');
        String path = q < 0 ? original : original.substring(0, q);
        String to = moved.get(path);
        if (to == null) {
            return original;
        }
        List<String> rest = new ArrayList<>();
        if (q >= 0) {
            for (String pair : original.substring(q + 1).split("&")) {
                String key = URLDecoder.decode(pair.split("=", 2)[0], StandardCharsets.UTF_8);
                if (bugInPath && BUG_FORM.equals(path) && "bug".equals(key) && to.equals("/bugs/new")) {
                    String id = pair.contains("=") ? URLDecoder.decode(pair.split("=", 2)[1], StandardCharsets.UTF_8) : "";
                    if (!id.isBlank()) {
                        to = "/bugs/" + UriUtils.encodePathSegment(id, StandardCharsets.UTF_8).replace(";", "%3B");
                    }
                    continue;
                }
                if (!pair.isEmpty()) {
                    rest.add(pair);
                }
            }
        }
        return to + (rest.isEmpty() ? "" : "?" + String.join("&", rest));
    }

    @Override
    public String toString() {
        return name;
    }
}
