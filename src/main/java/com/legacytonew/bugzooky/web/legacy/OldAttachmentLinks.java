package com.legacytonew.bugzooky.web.legacy;

import java.io.IOException;

import com.legacytonew.bugzooky.web.api.ApiPaths;
import com.legacytonew.bugzooky.web.security.Logins;
import com.legacytonew.bugzooky.web.security.PublicEndpoint;
import com.legacytonew.bugzooky.web.spa.AppRoutes;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * The address the pages linked a bug's attachment at, {@code /attachment/{bug}/{index}} (BHV-048), kept
 * working (ADR-005, W9.S5). Someone logged in is sent to the file at the API's address for it. Anyone else
 * is sent to the app's login, and from there to the bug, which lists its files: the API would answer them
 * with a 401 problem, which is no page to land on. Neither is for good, since the answer depends on who
 * asks. Only numbers are taken, so nothing typed into the address reaches the address sent back.
 */
@Controller
@PublicEndpoint
public class OldAttachmentLinks {

    @RequestMapping(method = {RequestMethod.GET, RequestMethod.HEAD}, path = "/attachment/{bug:\\d+}/{index:\\d+}")
    public void file(@PathVariable String bug, @PathVariable String index, HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        String to = Logins.current().isPresent()
                ? ApiPaths.BASE + "/bugs/" + bug + "/attachments/" + index
                : AppRoutes.appScreenFor("/login").orElseThrow() + "?next=/bugs/" + bug;
        response.sendRedirect(request.getContextPath() + to);
    }
}
