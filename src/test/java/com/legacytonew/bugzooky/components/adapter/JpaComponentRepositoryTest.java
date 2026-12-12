package com.legacytonew.bugzooky.components.adapter;

import com.legacytonew.bugzooky.components.application.port.ComponentRepository;
import com.legacytonew.bugzooky.components.application.port.ComponentRepositoryContract;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** The JPA adapter (W5.S1, ADR-015) passes the same contract as the in-memory one, on H2. */
@SpringBootTest(properties = "bugzooky.storage=jpa")
@ActiveProfiles(TestResetController.PROFILE)
class JpaComponentRepositoryTest extends ComponentRepositoryContract {

    @Autowired
    ComponentRepository stored;

    @Override
    protected ComponentRepository newRepository() {
        stored.deleteAll();
        return stored;
    }
}
