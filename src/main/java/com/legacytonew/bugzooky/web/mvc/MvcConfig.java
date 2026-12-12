package com.legacytonew.bugzooky.web.mvc;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import java.util.Locale;

import jakarta.servlet.DispatcherType;

import org.springframework.format.FormatterRegistry;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.mvc.convert.EntityIdConverter;
import com.legacytonew.bugzooky.web.mvc.convert.PercentFormatterFactory;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC setup for the Thymeleaf pages: every handler needs a login unless it is public, and a
 * request that can't be decoded is refused before anything reads it. Form fields bind bugs, components
 * and people by id, and {@code @Percent} fields as percentages, like the legacy converters (W3.S3).
 */
@Configuration
public class MvcConfig implements WebMvcConfigurer {

    private final BugService bugs;
    private final ComponentService components;
    private final PersonService people;

    public MvcConfig(BugService bugs, ComponentService components, PersonService people) {
        this.bugs = bugs;
        this.components = components;
        this.people = people;
    }

    @Override
    public void addFormatters(FormatterRegistry registry) {
        addIdConverter(registry, Bug.class, new EntityIdConverter<>("Bug", bugs::find, Bug::getId));
        addIdConverter(registry, Component.class, new EntityIdConverter<>("Component", components::find, Component::getId));
        addIdConverter(registry, Person.class, new EntityIdConverter<>("Person", people::find, Person::getId));
        registry.addFormatterForFieldAnnotation(new PercentFormatterFactory());
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LoginRequiredInterceptor());
    }

    private static <T> void addIdConverter(FormatterRegistry registry, Class<T> type, EntityIdConverter<T> converter) {
        registry.addConverter(String.class, type, converter);
        registry.addConverter(type, String.class, converter::print);
    }

    /**
     * The server's locale for every request, as Stripes picked it (BHV-049, BUG-019, preserved): pages
     * declare it as Content-Language and print numbers and dates in it, whatever the browser asks for.
     */
    @Bean
    public LocaleResolver localeResolver() {
        return new FixedLocaleResolver(Locale.getDefault());
    }

    /** Where Stripes' filter ran: requests (not forwards) to {@code .action} addresses, after the checks above. */
    @Bean
    public FilterRegistrationBean<LegacyLanguageFilter> legacyLanguageFilter(LocaleResolver localeResolver) {
        FilterRegistrationBean<LegacyLanguageFilter> reg = new FilterRegistrationBean<>(new LegacyLanguageFilter(localeResolver));
        reg.setName("LegacyLanguageFilter");
        reg.addUrlPatterns("*.action");
        reg.setDispatcherTypes(DispatcherType.REQUEST);
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 100);
        return reg;
    }

    /** After Spring's character-encoding filter, which must set UTF-8 before anything parses. */
    @Bean
    public FilterRegistrationBean<MalformedRequestFilter> malformedRequestFilter() {
        FilterRegistrationBean<MalformedRequestFilter> reg = new FilterRegistrationBean<>(new MalformedRequestFilter());
        reg.setName("MalformedRequestFilter");
        reg.addUrlPatterns("/*");
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 50);
        return reg;
    }
}
