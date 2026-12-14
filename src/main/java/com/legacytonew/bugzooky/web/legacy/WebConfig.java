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
 * The entry URLs, and Bugzooky's entry address index.jsp ({@link JspViewsOnlyFilter}), send the browser
 * to the app's login screen in one step (ADR-005, W9.S5), not for good: where the app starts may change.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/", JspViewsOnlyFilter.LOGIN);
        registry.addRedirectViewController("/bugzooky", JspViewsOnlyFilter.LOGIN);
        registry.addRedirectViewController("/bugzooky/", JspViewsOnlyFilter.LOGIN);
    }

    /** A JSP address asked for directly is not found (DEV-022, BUG-033); the entry address leads to the login. */
    @Bean
    public FilterRegistrationBean<JspViewsOnlyFilter> jspViewsOnlyFilter() {
        FilterRegistrationBean<JspViewsOnlyFilter> reg = new FilterRegistrationBean<>(new JspViewsOnlyFilter());
        reg.addUrlPatterns("*.jsp");
        reg.setDispatcherTypes(DispatcherType.REQUEST);
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 90);
        return reg;
    }
}
