package com.legacytonew.bugzooky.parity.postgres;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.parity.runner.ParityRunner;
import com.legacytonew.bugzooky.parity.runner.ScenarioResult;
import com.legacytonew.bugzooky.parity.runner.Verdict;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalogs;
import com.legacytonew.bugzooky.support.PostgresContainer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The whole parity suite on PostgreSQL (W5.S6): every scenario through the HTML driver against the app
 * started on a database in a container, which this driver can restart, so the restart scenario runs here
 * (DEV-006). Skipped where Docker isn't running.
 */
@Testcontainers(disabledWithoutDocker = true)
class PostgresParityTest {

    @Container
    static final PostgreSQLContainer DATABASE = new PostgreSQLContainer(PostgresContainer.IMAGE);

    private static final List<ScenarioResult> RESULTS = Collections.synchronizedList(new ArrayList<>());
    private static PostgresApp app;

    @BeforeAll
    static void startTheApp() {
        app = new PostgresApp(DATABASE);
        app.start();
    }

    @AfterAll
    static void stopTheApp() {
        if (app != null) {
            app.close();
        }
    }

    @TestFactory
    Stream<DynamicNode> scenarios() {
        Stream<DynamicNode> all = ParityRunner.dynamicTests(ScenarioCatalogs.all(), List.of(new PostgresHtmlDriver(app)),
                RESULTS::add);
        return Stream.concat(all, Stream.of(DynamicTest.dynamicTest("the restart scenario ran and passed", () ->
                assertThat(RESULTS).filteredOn(r -> r.behaviours().contains("BHV-046"))
                        .singleElement().extracting(ScenarioResult::verdict).isEqualTo(Verdict.PASS)),
                DynamicTest.dynamicTest("the app was really restarted", () ->
                        assertThat(app.starts()).as("starts").isGreaterThan(1))));
    }
}
