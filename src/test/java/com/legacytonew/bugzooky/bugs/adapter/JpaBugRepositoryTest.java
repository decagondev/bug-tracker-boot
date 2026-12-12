package com.legacytonew.bugzooky.bugs.adapter;

import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.bugs.application.port.BugRepositoryContract;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** The JPA adapter (W5.S2, ADR-015) passes the same contract as the in-memory one, on H2. */
@SpringBootTest(properties = "bugzooky.storage=jpa")
@ActiveProfiles(TestResetController.PROFILE)
class JpaBugRepositoryTest extends BugRepositoryContract {

    @Autowired
    BugRepository stored;

    @Override
    protected BugRepository newRepository() {
        stored.deleteAll();
        return stored;
    }
}
