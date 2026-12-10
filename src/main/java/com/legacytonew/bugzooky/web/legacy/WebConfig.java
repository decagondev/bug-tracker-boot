package com.legacytonew.bugzooky.web.legacy;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC configuration. The first Spring-handled routes, living next to Stripes:
 * the DispatcherServlet owns "/", so JSP welcome files are not used for directory URLs.
 * Send the entry URLs to Bugzooky's legacy index.jsp, which forwards to the login ActionBean.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/", "/bugzooky/index.jsp");
        registry.addRedirectViewController("/bugzooky", "/bugzooky/index.jsp");
        registry.addRedirectViewController("/bugzooky/", "/bugzooky/index.jsp");
    }
}
