package com.legacytonew.bugzooky.web.legacy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.legacytonew.bugzooky.web.mvc.PublicEndpoint;
import com.legacytonew.bugzooky.web.mvc.admin.AdministerController;
import com.legacytonew.bugzooky.web.mvc.bugs.BugListController;
import com.legacytonew.bugzooky.web.mvc.bugs.MultiBugController;
import com.legacytonew.bugzooky.web.mvc.bugs.SingleBugController;
import com.legacytonew.bugzooky.web.mvc.login.LoginController;
import com.legacytonew.bugzooky.web.mvc.register.RegisterController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.util.UriUtils;

/**
 * The original's addresses, kept working (DEV-011, W4.S6, ADR-013). A GET or HEAD is sent to the page's
 * new address for good (301), with the same query; any other method is sent on with its body (308), since
 * a 301 lets a browser turn a post into a GET. The bug form's {@code ?bug=<id>} becomes the path
 * {@code /bugs/<id>}. Nothing needs a login here: the new address asks for one where it did.
 */
@Controller
@PublicEndpoint
public class LegacyAddresses {

    /** Each legacy address and the page it moved to. */
    public static final Map<String, String> MOVED = Map.of(
            "/bugzooky/BugList.action", BugListController.PATH,
            "/bugzooky/SingleBug.action", SingleBugController.PATH,
            "/bugzooky/MultiBug.action", MultiBugController.PATH,
            "/bugzooky/AdministerComponents.action", AdministerController.COMPONENTS,
            "/bugzooky/AdministerPeople.action", AdministerController.PEOPLE,
            "/bugzooky/Login.action", LoginController.LOGIN,
            "/bugzooky/Logout.action", LoginController.LOGOUT,
            "/bugzooky/Register.action", RegisterController.REGISTER);

    private static final String BUG = "bug";

    @RequestMapping({"/bugzooky/BugList.action", "/bugzooky/SingleBug.action", "/bugzooky/MultiBug.action",
            "/bugzooky/AdministerComponents.action", "/bugzooky/AdministerPeople.action", "/bugzooky/Login.action",
            "/bugzooky/Logout.action", "/bugzooky/Register.action"})
    public void moved(HttpServletRequest request, HttpServletResponse response) {
        boolean read = "GET".equals(request.getMethod()) || "HEAD".equals(request.getMethod());
        response.setStatus(read ? HttpServletResponse.SC_MOVED_PERMANENTLY : 308);
        response.setHeader("Location", request.getContextPath() + newAddress(request.getServletPath(),
                request.getQueryString(), read));
    }

    /**
     * Where a legacy address and query go: for the bug form read with a {@code bug} named, that bug's own
     * page (the first {@code bug} if several; a blank one is the add form), the rest of the query kept.
     */
    public static String newAddress(String legacyPath, String query, boolean read) {
        String path = MOVED.get(legacyPath);
        List<String> rest = new ArrayList<>();
        String bug = null;
        for (String pair : query == null || query.isEmpty() ? new String[0] : query.split("&")) {
            String name = UriUtils.decode(pair.split("=", 2)[0], "UTF-8");
            if (read && bug == null && SingleBugController.PATH.equals(path) && BUG.equals(name)) {
                bug = pair.contains("=") ? UriUtils.decode(pair.split("=", 2)[1].replace("+", " "), "UTF-8") : "";
            } else {
                rest.add(pair);
            }
        }
        if (read && SingleBugController.PATH.equals(path)) {
            // ";" too: in a path it would start a parameter, which the server drops.
            path = bug == null || bug.isBlank() ? SingleBugController.NEW
                    : "/bugs/" + UriUtils.encodePathSegment(bug, "UTF-8").replace(";", "%3B");
        }
        return path + (rest.isEmpty() ? "" : "?" + String.join("&", rest));
    }
}
