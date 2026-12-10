package com.legacytonew.bugzooky.web.mvc;

import java.util.List;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** A test-only Spring MVC page on the shared layout, on a URL Stripes doesn't know. */
@TestConfiguration
class LayoutPreviewConfig {

    static final String PATH = "/bugzooky/LayoutPreview.action";

    @Bean
    LayoutPreviewController layoutPreviewController() {
        return new LayoutPreviewController();
    }

    /**
     * A handler through {@code @RequestMapping} on the type, not {@code @Controller}: component scanning
     * would pick up a {@code @Controller} and put this page into every test's app.
     */
    @RequestMapping
    @PublicEndpoint // the anonymous layout test needs it
    static class LayoutPreviewController {

        @GetMapping(PATH)
        String preview(@RequestParam(defaultValue = "Bug List") String title,
                       @RequestParam(required = false) String sourcePage,
                       @RequestParam(required = false) List<String> message, Model model) {
            model.addAttribute("title", title);
            model.addAttribute("sourcePage", sourcePage);
            model.addAttribute("messages", message);
            return "test/layout-preview";
        }
    }
}
