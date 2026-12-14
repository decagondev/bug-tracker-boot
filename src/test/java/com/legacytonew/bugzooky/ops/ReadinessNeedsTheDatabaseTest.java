package com.legacytonew.bugzooky.ops;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.DirtiesContext;

/**
 * W9.S6: the readiness probe needs the database, the liveness probe doesn't. When the database stops
 * answering, a load balancer should stop sending requests, and an orchestrator should not restart a
 * process that would come back no better. The database's connections are closed here to stand in for
 * that, so the app this class used is thrown away after it.
 */
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReadinessNeedsTheDatabaseTest extends BugzookyWebTest {

    @Autowired
    private DataSource database;

    @Test
    void withoutItsDatabaseTheAppIsAliveButNotReady() throws Exception {
        assertThat(web.get("/actuator/health/readiness").status()).as("ready to begin with").isEqualTo(200);

        database.unwrap(HikariDataSource.class).close();

        Page ready = web.get("/actuator/health/readiness");
        assertThat(ready.status()).as(ready.toString()).isEqualTo(503);
        assertThat(ready.body()).contains("\"status\":\"DOWN\"").as("and still says nothing of why").doesNotContain("components", "Hikari");
        assertThat(web.get("/actuator/health/liveness").status()).as("alive: a restart wouldn't bring the database back").isEqualTo(200);
        assertThat(web.get("/actuator/health").status()).isEqualTo(503);
    }
}
