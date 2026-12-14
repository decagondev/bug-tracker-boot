package com.legacytonew.bugzooky;

import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

/** The jar's entry point starts this application with the arguments it was given. */
class BugzookyApplicationTest {

    @Test
    void mainStartsTheApplicationWithItsArguments() {
        String[] args = {"--server.port=0"};
        try (MockedStatic<SpringApplication> spring = mockStatic(SpringApplication.class)) {
            BugzookyApplication.main(args);

            spring.verify(() -> SpringApplication.run(BugzookyApplication.class, args));
        }
    }
}
