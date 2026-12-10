package com.legacytonew.bugzooky.web.mvc;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC setup for the Thymeleaf pages: every handler needs a login unless it is public, and a
 * request that can't be decoded is refused before anything reads it.
 */
@Configuration
public class MvcConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LoginRequiredInterceptor());
    }

    /**
     * After Spring's character-encoding filter (which must set UTF-8 before anything parses) and before
     * Stripes ({@code StripesConfig}, at highest precedence + 100).
     */
    @Bean
    public FilterRegistrationBean<MalformedRequestFilter> malformedRequestFilter() {
        FilterRegistrationBean<MalformedRequestFilter> reg = new FilterRegistrationBean<>(new MalformedRequestFilter());
        reg.setName("MalformedRequestFilter");
        reg.addUrlPatterns("/*");
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 50);
        return reg;
    }
}
