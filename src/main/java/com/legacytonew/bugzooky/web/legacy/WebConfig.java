package com.legacytonew.bugzooky.web.legacy;

import jakarta.servlet.DispatcherType;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC configuration for the legacy addresses. The DispatcherServlet owns "/", so there are no
 * welcome files for directory URLs.
 * Send the entry URLs to Bugzooky's entry address, index.jsp, which forwards to the login page
 * ({@link JspViewsOnlyFilter}; no JSP is behind it since the Wave 3 gate).
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/", "/bugzooky/index.jsp");
        registry.addRedirectViewController("/bugzooky", "/bugzooky/index.jsp");
        registry.addRedirectViewController("/bugzooky/", "/bugzooky/index.jsp");
    }

    /** A JSP address asked for directly is not found (DEV-022, BUG-033); the entry address forwards to login. */
    @Bean
    public FilterRegistrationBean<JspViewsOnlyFilter> jspViewsOnlyFilter() {
        FilterRegistrationBean<JspViewsOnlyFilter> reg = new FilterRegistrationBean<>(new JspViewsOnlyFilter());
        reg.addUrlPatterns("*.jsp");
        reg.setDispatcherTypes(DispatcherType.REQUEST);
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 90);
        return reg;
    }
}
