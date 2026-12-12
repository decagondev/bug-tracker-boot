package com.legacytonew.bugzooky.people.adapter;

import com.legacytonew.bugzooky.people.application.port.PersonRepository;
import com.legacytonew.bugzooky.people.application.port.PersonRepositoryContract;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** The JPA adapter (W5.S1, ADR-015) passes the same contract as the in-memory one, on H2. */
@SpringBootTest(properties = "bugzooky.storage=jpa")
@ActiveProfiles(TestResetController.PROFILE)
class JpaPersonRepositoryTest extends PersonRepositoryContract {

    @Autowired
    PersonRepository stored;

    @Override
    protected PersonRepository newRepository() {
        stored.deleteAll();
        return stored;
    }
}
