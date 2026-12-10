package com.legacytonew.bugzooky;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;

/**
 * Spring Boot entry point. Runs the legacy Stripes Bugzooky app on embedded Tomcat.
 *
 * Extending SpringBootServletInitializer keeps the war deployable to an external
 * Tomcat as well, which is how the original app was run.
 */
@SpringBootApplication
public class BugzookyApplication extends SpringBootServletInitializer {

    public static void main(String[] args) {
        SpringApplication.run(BugzookyApplication.class, args);
    }

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder) {
        return builder.sources(BugzookyApplication.class);
    }
}
