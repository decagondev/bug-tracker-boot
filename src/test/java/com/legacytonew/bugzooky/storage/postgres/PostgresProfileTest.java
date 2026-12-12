package com.legacytonew.bugzooky.storage.postgres;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.support.PostgresContainer;
import java.sql.Connection;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The postgres profile on its own (W5.S4): the data goes to PostgreSQL through the JPA adapters, and no
 * seed is loaded. The container stands in for the database the profile's URL names.
 */
@SpringBootTest
@ActiveProfiles("postgres")
@Import(PostgresContainer.class)
@Testcontainers(disabledWithoutDocker = true)
@DisabledIfSystemProperty(named = "bugzooky.storage", matches = ".+", disabledReason = "a run on a chosen store")
class PostgresProfileTest {

    @Autowired
    DataSource dataSource;

    @Autowired
    BugRepository bugs;

    @Test
    void theDataGoesToPostgresWithNoSeed() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("PostgreSQL");
        }
        assertThat(AopUtils.getTargetClass(bugs).getSimpleName()).isEqualTo("JpaBugRepository");
        assertThat(bugs.findAll()).isEmpty();
    }
}
