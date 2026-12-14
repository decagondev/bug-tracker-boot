package com.legacytonew.bugzooky.web.legacy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.legacytonew.bugzooky.web.security.PublicEndpoint;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.util.UriUtils;

/**
 * The original's addresses, kept working (DEV-011, W4.S6, ADR-013). A GET or HEAD is sent for good (301),
 * with the same query, to the address its page had, which leads on to the React app's screen
 * ({@code AppRoutesFilter}). The bug form's {@code ?bug=<id>} becomes the path {@code /bugs/<id>}. Since
 * the pages were deleted (W9.S4) nothing answers a post here. Nothing needs a login here: the app asks
 * for one where it needs it.
 */
@Controller
@PublicEndpoint
public class LegacyAddresses {

    private static final String BUG_FORM = "/bugs/form";

    /** Each legacy address and the page it moved to. */
    public static final Map<String, String> MOVED = Map.of(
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
        response.setHeader("Location", request.getContextPath() + newAddress(request.getServletPath(),
                request.getQueryString()));
    }

    /**
     * Where a legacy address and query go: for the bug form with a {@code bug} named, that bug's own
     * page (the first {@code bug} if several; a blank one is the add form), the rest of the query kept.
     */
    public static String newAddress(String legacyPath, String query) {
        String path = MOVED.get(legacyPath);
        List<String> rest = new ArrayList<>();
        String bug = null;
        for (String pair : query == null || query.isEmpty() ? new String[0] : query.split("&")) {
            String name = UriUtils.decode(pair.split("=", 2)[0], "UTF-8");
            if (bug == null && BUG_FORM.equals(path) && BUG.equals(name)) {
                bug = pair.contains("=") ? UriUtils.decode(pair.split("=", 2)[1].replace("+", " "), "UTF-8") : "";
            } else {
                rest.add(pair);
            }
        }
        if (BUG_FORM.equals(path)) {
            // ";" too: in a path it would start a parameter, which the server drops.
            path = bug == null || bug.isBlank() ? "/bugs/new"
                    : "/bugs/" + UriUtils.encodePathSegment(bug, "UTF-8").replace(";", "%3B");
        }
        return path + (rest.isEmpty() ? "" : "?" + String.join("&", rest));
    }
}
