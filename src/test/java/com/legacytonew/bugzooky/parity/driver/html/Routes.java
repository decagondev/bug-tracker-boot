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
 * Where the original keeps its pages: the HTML driver opens a screen, a bug or a scenario's address
 * through this table. Until W9.S4 a second table held this app's own page addresses (DEV-011); the pages
 * are deleted, and the driver now runs only against the original ({@code baseline/wave-0}).
 */
public final class Routes {

    /** The original's addresses, as Stripes bound them: {@code /bugzooky/BugList.action} and so on. */
    public static final Routes ORIGINAL = new Routes();

    private static final Map<Screen, String> PAGES = Map.of(
            Screen.LOGIN, "/bugzooky/Login.action",
            Screen.REGISTER, "/bugzooky/Register.action",
            Screen.BUG_LIST, "/bugzooky/BugList.action",
            Screen.BUG_FORM, "/bugzooky/SingleBug.action",
            Screen.BULK_FORM, "/bugzooky/MultiBug.action",
            Screen.ADMIN, "/bugzooky/AdministerComponents.action",
            Screen.EXIT, "/bugzooky/Logout.action"); // opening it logs out
    private static final String BUG_FORM = "/bugzooky/SingleBug.action";

    private Routes() {
    }

    /** The address that opens {@code screen}; null when no page opens it directly. */
    public String page(Screen screen) {
        return PAGES.get(screen);
    }

    /** The form for the bug typed as {@code typedId} (any text, as a person might type it). */
    public String bug(String typedId) {
        return BUG_FORM + "?bug=" + java.net.URLEncoder.encode(typedId, StandardCharsets.UTF_8);
    }

    /** The address for {@code original}, an address of the original's from the context root with any query. */
    public String address(String original) {
        return original;
    }

    @Override
    public String toString() {
        return "original";
    }
}
