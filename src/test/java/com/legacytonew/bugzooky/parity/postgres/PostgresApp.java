package com.legacytonew.bugzooky.parity.postgres;

import com.legacytonew.bugzooky.BugzookyApplication;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.net.URI;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The app on PostgreSQL, started and restarted on one port (W5.S6), as an operator would run it: the data
 * is in the database, so a restart keeps it (DEV-006). The test profile adds the seed and the reset hook.
 */
final class PostgresApp implements AutoCloseable {

    private final PostgreSQLContainer database;
    private final int port;
    private ConfigurableApplicationContext app;
    private int starts;

    PostgresApp(PostgreSQLContainer database) {
        this.database = database;
        this.port = freePort();
    }

    URI contextRoot() {
        return URI.create("http://localhost:" + port + "/examples");
    }

    /** How many times the app was started: more than once means a restart really happened. */
    int starts() {
        return starts;
    }

    void start() {
        starts++;
        // Command-line arguments, so a -D setting for the build's own runs can't redirect this one.
        app = new SpringApplicationBuilder(BugzookyApplication.class).run(
                "--spring.profiles.active=" + TestResetController.PROFILE,
                "--server.port=" + port,
                "--bugzooky.storage=jpa",
                "--spring.datasource.url=" + database.getJdbcUrl(),
                "--spring.datasource.username=" + database.getUsername(),
                "--spring.datasource.password=" + database.getPassword());
    }

    /** Stops the app and starts it again on the same database and port. */
    void restart() {
        app.close();
        start();
    }

    @Override
    public void close() {
        if (app != null) {
            app.close();
        }
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
