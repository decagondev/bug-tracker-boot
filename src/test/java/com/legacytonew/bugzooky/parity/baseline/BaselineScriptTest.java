package com.legacytonew.bugzooky.parity.baseline;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * {@code scripts/baseline.sh} keeps track of the baseline it started, so a restart stops it and frees
 * the port. Opt-in with {@code -Dbaseline.scripts=true}: it starts the original app (about 10 s each).
 */
@EnabledIfSystemProperty(named = "baseline.scripts", matches = "true")
class BaselineScriptTest {

    private static final String GIT_BASH = "C:/Program Files/Git/bin/bash.exe";
    private static final int PORT = 18080;

    @AfterEach
    void stop() throws Exception {
        run("scripts/baseline.sh stop");
    }

    @Test
    void BUG028_aBaselineWhosePidFileWasLostIsStillStoppedAndRestarted() throws Exception {
        assertThat(run("scripts/baseline.sh start")).contains("running (pid");
        Files.delete(Path.of(".baseline/baseline.pid"));

        assertThat(run("scripts/baseline.sh status")).contains("running (pid");
        run("scripts/baseline.sh stop");
        waitForPortToClose();
        assertThat(listening()).as("stop frees the port even without the pid file").isFalse();
        assertThat(run("scripts/baseline.sh start")).contains("running (pid");
    }

    @Test
    void aRestartStopsTheBaselineItStartedAndFreesThePort() throws Exception {
        for (int round = 1; round <= 3; round++) {
            assertThat(run("scripts/baseline.sh start")).as("start, round %d", round).contains("running (pid");
            assertThat(listening()).as("listening after start, round %d", round).isTrue();
            assertThat(run("scripts/baseline.sh status")).as("status, round %d", round).contains("running");
            run("scripts/baseline.sh stop");
            waitForPortToClose();
            assertThat(listening()).as("port freed by stop, round %d", round).isFalse();
        }
    }

    private static void waitForPortToClose() throws InterruptedException {
        for (int i = 0; i < 20 && listening(); i++) {
            Thread.sleep(250);
        }
    }

    private static boolean listening() {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", PORT), 500);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static String run(String script) throws IOException, InterruptedException {
        String bash = new File(GIT_BASH).exists() ? GIT_BASH : "bash";
        Process p = new ProcessBuilder(List.of(bash, "-c", script)).redirectErrorStream(true)
                .directory(Path.of("").toAbsolutePath().toFile()).start();
        String out = new String(p.getInputStream().readAllBytes());
        p.waitFor();
        return out;
    }
}
