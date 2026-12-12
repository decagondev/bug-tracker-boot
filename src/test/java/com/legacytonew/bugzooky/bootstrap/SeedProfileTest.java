package com.legacytonew.bugzooky.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

/** W5.S4 (US-08): the legacy seed data is loaded only in the dev profile, the default, and the tests'. */
class SeedProfileTest {

    @Nested
    @SpringBootTest
    class WithNoProfileChosen {

        @Autowired
        ApplicationContext context;

        @Autowired
        BugService bugs;

        @Test
        void theAppRunsAsDevWithTheSeed() {
            assertThat(context.getEnvironment().getActiveProfiles()).isEmpty();
            assertThat(context.getEnvironment().getDefaultProfiles()).containsExactly("dev");
            assertThat(bugs.findAll()).hasSize(5);
        }
    }

    @Nested
    @SpringBootTest
    @ActiveProfiles("live")
    class WithAnotherProfile {

        @Autowired
        ApplicationContext context;

        @Autowired
        BugService bugs;

        @Autowired
        ComponentService components;

        @Autowired
        PersonService people;

        @Test
        void theAppStartsEmpty() {
            assertThat(context.getBeanNamesForType(DevDataSeeder.class)).isEmpty();
            assertThat(bugs.findAll()).isEmpty();
            assertThat(components.findAll()).isEmpty();
            assertThat(people.findAll()).isEmpty();
        }
    }
}
