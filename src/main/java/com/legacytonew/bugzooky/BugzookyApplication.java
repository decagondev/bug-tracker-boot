package com.legacytonew.bugzooky;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entry point: Bugzooky on embedded Tomcat, from an executable jar
 * ({@code java -jar target/bugzooky-boot.jar}). Until W4.S4 it was a war that an external Tomcat could
 * also run, as the original was.
 */
@SpringBootApplication
public class BugzookyApplication {

    public static void main(String[] args) {
        SpringApplication.run(BugzookyApplication.class, args);
    }
}
