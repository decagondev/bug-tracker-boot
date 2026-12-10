package com.legacytonew.bugzooky.web.mvc.convert;

import java.util.stream.Collectors;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.mvc.PublicEndpoint;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/** A test-only form bound by Spring MVC with the W3.S3 formatters. */
@TestConfiguration
class BindingPreviewConfig {

    static final String PATH = "/bugzooky/BindingPreview.action";

    @Bean
    BindingPreviewController bindingPreviewController() {
        return new BindingPreviewController();
    }

    /** The fields a bug form binds through converters. */
    public static class Form {
        private Bug bug;
        private Component component;
        private Person owner;
        @Percent
        private Float percentComplete;

        public Bug getBug() { return bug; }
        public void setBug(Bug bug) { this.bug = bug; }
        public Component getComponent() { return component; }
        public void setComponent(Component component) { this.component = component; }
        public Person getOwner() { return owner; }
        public void setOwner(Person owner) { this.owner = owner; }
        public Float getPercentComplete() { return percentComplete; }
        public void setPercentComplete(Float percentComplete) { this.percentComplete = percentComplete; }
    }

    /** Through {@code @RequestMapping} on the type, not {@code @Controller}: see LayoutPreviewConfig. */
    @RequestMapping
    @PublicEndpoint
    static class BindingPreviewController {

        @PostMapping(PATH)
        @ResponseBody
        String bind(@ModelAttribute("form") Form form, BindingResult result) {
            String errors = result.getFieldErrors().stream()
                    .map(e -> e.getField() + ":" + e.getCode() + ":" + e.getRejectedValue()).sorted()
                    .collect(Collectors.joining(","));
            return "bug=" + (form.getBug() == null ? null : form.getBug().getId())
                    + " component=" + (form.getComponent() == null ? null : form.getComponent().getName())
                    + " owner=" + (form.getOwner() == null ? null : form.getOwner().getUsername())
                    + " percent=" + form.getPercentComplete() + " errors=[" + errors + "]";
        }

        @GetMapping(PATH)
        String show(@ModelAttribute("form") Form form, Model model) {
            return "test/binding-preview";
        }
    }
}
