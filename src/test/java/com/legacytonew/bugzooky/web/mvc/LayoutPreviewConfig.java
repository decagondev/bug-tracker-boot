package com.legacytonew.bugzooky.web.mvc;

import java.util.List;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** A test-only Spring MVC page on the shared layout, on a URL Stripes doesn't know. */
@TestConfiguration
class LayoutPreviewConfig {

    static final String PATH = "/bugzooky/LayoutPreview.action";

    /**
     * A {@code @Controller} (Spring 6 finds handlers only by it, W4.S3) nested in this configuration: a test
     * that imports the configuration registers it, and component scanning leaves it out (Spring Boot's test
     * filter skips classes nested in a {@code @TestConfiguration}), so no other test's app has the page.
     */
    @Controller
    @PublicEndpoint // the anonymous layout test needs it
    static class LayoutPreviewController {

        @GetMapping(PATH)
        String preview(@RequestParam(defaultValue = "Bug List") String title,
                       @RequestParam(required = false) List<String> message, Model model) {
            model.addAttribute("title", title);
            model.addAttribute("messages", message);
            return "test/layout-preview";
        }
    }
}
