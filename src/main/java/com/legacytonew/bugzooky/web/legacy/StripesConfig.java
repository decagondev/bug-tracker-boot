package com.legacytonew.bugzooky.web.legacy;

import javax.servlet.DispatcherType;

import net.sourceforge.stripes.controller.DynamicMappingFilter;
import net.sourceforge.stripes.controller.StripesFilter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Replaces the Stripes section of the original WEB-INF/web.xml.
 *
 * The two Stripes filters are registered as Spring beans with the same init parameters
 * and URL patterns they had in web.xml. Stripes still does all the request handling;
 * Spring Boot only hosts it.
 */
@Configuration
public class StripesConfig {

    @Bean
    public FilterRegistrationBean<StripesFilter> stripesFilter(
            @Value("${stripes.encryption-key}") String encryptionKey) {
        FilterRegistrationBean<StripesFilter> reg = new FilterRegistrationBean<>(new StripesFilter());
        reg.setName("StripesFilter");
        reg.addUrlPatterns("*.jsp", "*.action");
        reg.setDispatcherTypes(DispatcherType.REQUEST);
        reg.addInitParameter("ActionResolver.Packages", "net.sourceforge.stripes.examples.bugzooky");
        // W2.S4: Stripes' own Spring integration, so ActionBeans get services through @SpringBean.
        // W3.S13: no Stripes page is left, so neither is the check that refused their crafted posts (W3.S2,
        // DEV-010); the Spring pages make it themselves.
        reg.addInitParameter("Extension.Packages",
                "net.sourceforge.stripes.examples.bugzooky.ext,net.sourceforge.stripes.integration.spring");
        reg.addInitParameter("Stripes.EncryptionKey", encryptionKey);
        // New vs web.xml: classpath scanning that works inside Boot's executable war.
        reg.addInitParameter("VFS.Classes", SpringBootVFS.class.getName());
        reg.setAsyncSupported(true);
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 100);
        return reg;
    }

    /** Before Stripes: a JSP asked for directly is not found (DEV-022, BUG-033); forwards still reach it. */
    @Bean
    public FilterRegistrationBean<JspViewsOnlyFilter> jspViewsOnlyFilter() {
        FilterRegistrationBean<JspViewsOnlyFilter> reg = new FilterRegistrationBean<>(new JspViewsOnlyFilter());
        reg.addUrlPatterns("*.jsp");
        reg.setDispatcherTypes(DispatcherType.REQUEST);
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 90);
        return reg;
    }

    /** Must run after StripesFilter, as in web.xml ("this filter always should be the last filter defined"). */
    @Bean
    public FilterRegistrationBean<DynamicMappingFilter> dynamicMappingFilter() {
        FilterRegistrationBean<DynamicMappingFilter> reg = new FilterRegistrationBean<>(new DynamicMappingFilter());
        reg.setName("DMF");
        reg.addUrlPatterns("/*");
        // web.xml also maps ERROR, but there the container wrote its own error pages. Under Spring Boot
        // every error is dispatched to Spring's /error page; DMF then traps that page's 404 status and
        // calls sendError() on the committed response, cutting the error body short (BUG-016). The legacy
        // app defines no error pages, so nothing of its own is lost by leaving ERROR out.
        reg.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.FORWARD, DispatcherType.INCLUDE);
        reg.setAsyncSupported(true);
        reg.setOrder(Ordered.LOWEST_PRECEDENCE);
        return reg;
    }
}
