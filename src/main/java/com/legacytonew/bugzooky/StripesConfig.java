package com.legacytonew.bugzooky;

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
        reg.addInitParameter("Extension.Packages", "net.sourceforge.stripes.examples.bugzooky.ext");
        reg.addInitParameter("Stripes.EncryptionKey", encryptionKey);
        // New vs web.xml: classpath scanning that works inside Boot's executable war.
        reg.addInitParameter("VFS.Classes", SpringBootVFS.class.getName());
        reg.setAsyncSupported(true);
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 100);
        return reg;
    }

    /** Must run after StripesFilter, as in web.xml ("this filter always should be the last filter defined"). */
    @Bean
    public FilterRegistrationBean<DynamicMappingFilter> dynamicMappingFilter() {
        FilterRegistrationBean<DynamicMappingFilter> reg = new FilterRegistrationBean<>(new DynamicMappingFilter());
        reg.setName("DMF");
        reg.addUrlPatterns("/*");
        reg.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.FORWARD,
                DispatcherType.INCLUDE, DispatcherType.ERROR);
        reg.setAsyncSupported(true);
        reg.setOrder(Ordered.LOWEST_PRECEDENCE);
        return reg;
    }
}
