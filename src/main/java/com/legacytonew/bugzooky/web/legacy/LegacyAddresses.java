package com.legacytonew.bugzooky.web.legacy;

import java.util.Map;

import com.legacytonew.bugzooky.web.security.PublicEndpoint;
import com.legacytonew.bugzooky.web.spa.AppRoutes;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.util.UriUtils;

/**
 * The original's addresses, kept working (DEV-011, W4.S6; final in W9.S5, ADR-005). A GET or HEAD is sent
 * for good (301), in one step, to the React app's screen for the page that was there. The bug form's
 * {@code ?bug=<id>} becomes the screen's path; the rest of a query is dropped, since the screens take none
 * of the pages' parameters. Nothing answers a post here, and nothing needs a login: the app asks for one
 * where it needs it.
 */
@Controller
@PublicEndpoint
public class LegacyAddresses {
    private static final String BUG_FORM = "/bugs/form";

    /** Each legacy address and the address its page had from W4.S6 to W9.S4, which names its screen. */
    static final Map<String, String> PAGES = Map.of(
            "/bugzooky/BugList.action", "/bugs",
            "/bugzooky/SingleBug.action", BUG_FORM,
            "/bugzooky/MultiBug.action", "/bugs/bulk",
            "/bugzooky/AdministerComponents.action", "/admin/components",
            "/bugzooky/AdministerPeople.action", "/admin/people",
            "/bugzooky/Login.action", "/login",
            "/bugzooky/Logout.action", "/logout",
            "/bugzooky/Register.action", "/register");

    private static final String BUG = "bug";

    @RequestMapping(method = {RequestMethod.GET, RequestMethod.HEAD}, path = {"/bugzooky/BugList.action",
            "/bugzooky/SingleBug.action", "/bugzooky/MultiBug.action", "/bugzooky/AdministerComponents.action",
            "/bugzooky/AdministerPeople.action", "/bugzooky/Login.action", "/bugzooky/Logout.action",
            "/bugzooky/Register.action"})
    public void moved(HttpServletRequest request, HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_MOVED_PERMANENTLY);
        response.setHeader("Location", request.getContextPath() + appScreenFor(request.getServletPath(),
                request.getQueryString()));
    }

    /**
     * The app's screen for a legacy address and query: for the bug form with a {@code bug} named, that
     * bug's screen (the first {@code bug} if several; a blank one is the add form).
     */
    static String appScreenFor(String legacyPath, String query) {
        String page = PAGES.get(legacyPath);
        if (BUG_FORM.equals(page)) {
            String bug = null;
            for (String pair : query == null || query.isEmpty() ? new String[0] : query.split("&")) {
                if (bug == null && BUG.equals(UriUtils.decode(pair.split("=", 2)[0], "UTF-8"))) {
                    bug = pair.contains("=") ? UriUtils.decode(pair.split("=", 2)[1].replace("+", " "), "UTF-8") : "";
                }
            }
            // ";" too: in a path it would start a parameter, which the server drops.
            page = bug == null || bug.isBlank() ? "/bugs/new"
                    : "/bugs/" + UriUtils.encodePathSegment(bug, "UTF-8").replace(";", "%3B");
        }
        return AppRoutes.appScreenFor(page).orElseThrow();
    }
}
