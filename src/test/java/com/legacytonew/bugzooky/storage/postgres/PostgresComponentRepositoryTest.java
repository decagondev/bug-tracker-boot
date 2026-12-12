package com.legacytonew.bugzooky.storage.postgres;

import com.legacytonew.bugzooky.components.application.port.ComponentRepository;
import com.legacytonew.bugzooky.components.application.port.ComponentRepositoryContract;
import com.legacytonew.bugzooky.support.PostgresContainer;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

/** The JPA adapter passes the same contract on PostgreSQL as on H2 and in memory (W5.S4, ADR-015). */
@SpringBootTest(properties = "bugzooky.storage=jpa")
@ActiveProfiles(TestResetController.PROFILE)
@Import(PostgresContainer.class)
@Testcontainers(disabledWithoutDocker = true)
class PostgresComponentRepositoryTest extends ComponentRepositoryContract {

    @Autowired
    ComponentRepository stored;

    @Override
    protected ComponentRepository newRepository() {
        stored.deleteAll();
        return stored;
    }
}
