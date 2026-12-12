package com.legacytonew.bugzooky.web.mvc;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/** Test-only Spring MVC handlers: one protected class with one public method, and one public class. */
@TestConfiguration
class SecurityPreviewConfig {

    static final String PROTECTED = "/bugzooky/ProtectedPreview.action";
    static final String OPEN_METHOD = "/bugzooky/ProtectedPreview/open.action";
    static final String PUBLIC = "/bugzooky/PublicPreview.action";

    /** A {@code @Controller} left out of component scanning: see {@code LayoutPreviewConfig}. */
    @Controller
    @ResponseBody
    static class ProtectedController {

        @GetMapping(PROTECTED)
        String whoAmI(HttpServletRequest request) {
            return "signed in as " + com.legacytonew.bugzooky.web.security.Logins.current().map(p -> p.getUsername()).orElse("nobody");
        }

        @PostMapping(PROTECTED)
        String post(HttpServletRequest request) {
            return whoAmI(request);
        }

        @PublicEndpoint
        @GetMapping(OPEN_METHOD)
        String open() {
            return "open method";
        }
    }

    @Controller
    @ResponseBody
    @PublicEndpoint
    static class OpenController {

        @GetMapping(PUBLIC)
        String open() {
            return "open class";
        }
    }
}
