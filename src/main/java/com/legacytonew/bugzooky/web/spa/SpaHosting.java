package com.legacytonew.bugzooky.web.spa;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * The React app at {@code /examples/app/} (W7.S2, ADR-004): its build is in the jar under {@code static/app/},
 * which Spring serves as files; the folder's address shows its {@code index.html}, and the address without the
 * slash is sent to the folder, so the page's relative addresses resolve inside it. Deep links into the app's
 * own routes come with W9.S1.
 */
@Configuration
class SpaHosting implements WebMvcConfigurer {

    /** Where the app is served, under the context path. */
    static final String PATH = "/app";

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController(PATH, PATH + "/").setStatusCode(HttpStatus.MOVED_PERMANENTLY);
        registry.addViewController(PATH + "/").setViewName("forward:" + PATH + "/index.html");
    }
}
