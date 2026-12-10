package com.legacytonew.bugzooky.parity.baseline;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * Starts, stops and restarts the untouched original app ({@code baseline/wave-0}) through
 * {@code scripts/baseline.sh}. It has no reset hook, so a restart is how its data goes back to the
 * seed (about 10 to 20 seconds).
 */
public final class BaselineApp {

    private static final String GIT_BASH = "C:/Program Files/Git/bin/bash.exe";

    private BaselineApp() {
    }

    /** Stops and starts the baseline, retrying while the old process lets go of the port. */
    public static void restart() {
        run("scripts/baseline.sh stop >/dev/null 2>&1; for i in 1 2 3 4 5 6; do "
                + "scripts/baseline.sh start >/dev/null 2>&1 && exit 0; sleep 3; done; exit 1", "restart");
    }

    public static void stop() {
        run("scripts/baseline.sh stop >/dev/null 2>&1; exit 0", "stop");
    }

    private static void run(String script, String what) {
        String bash = new File(GIT_BASH).exists() ? GIT_BASH : "bash";
        try {
            Process p = new ProcessBuilder(List.of(bash, "-c", script)).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes());
            if (p.waitFor() != 0) {
                throw new IllegalStateException("Could not " + what + " the baseline: " + out);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
