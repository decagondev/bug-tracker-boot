package com.legacytonew.bugzooky.web.mvc;

import javax.servlet.http.HttpServletRequest;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/** Test-only Spring MVC handlers: one protected class with one public method, and one public class. */
@TestConfiguration
class SecurityPreviewConfig {

    static final String PROTECTED = "/bugzooky/ProtectedPreview.action";
    static final String OPEN_METHOD = "/bugzooky/ProtectedPreview/open.action";
    static final String PUBLIC = "/bugzooky/PublicPreview.action";

    @Bean
    ProtectedController protectedPreviewController() {
        return new ProtectedController();
    }

    @Bean
    OpenController publicPreviewController() {
        return new OpenController();
    }

    /** Through {@code @RequestMapping} on the type, not {@code @Controller}: see LayoutPreviewConfig. */
    @RequestMapping
    @ResponseBody
    static class ProtectedController {

        @GetMapping(PROTECTED)
        String whoAmI(HttpServletRequest request) {
            return "signed in as " + SessionUser.of(request).map(p -> p.getUsername()).orElse("nobody");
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

    @RequestMapping
    @ResponseBody
    @PublicEndpoint
    static class OpenController {

        @GetMapping(PUBLIC)
        String open() {
            return "open class";
        }
    }
}
