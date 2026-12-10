package com.legacytonew.bugzooky.parity.golden;

import java.io.File;
import java.net.URI;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * The golden master against the untouched original: with {@code -Dgolden.baseline=<context root>}
 * (for example {@code http://localhost:18080/examples}), runs every exchange against
 * {@code baseline/wave-0}, restarting it with {@code scripts/baseline.sh} whenever an exchange changed
 * its data (it has no reset hook). Add {@code -Dgolden.update=true} to record the files; without it,
 * this is the differential check that the files still match the baseline.
 *
 * <p>Exchanges the baseline can't serve ({@link GoldenExchange#baselineGap}) are skipped here and
 * recorded from HEAD by {@link GoldenMasterTest}.
 */
@EnabledIfSystemProperty(named = "golden.baseline", matches = "https?://.+")
class GoldenBaselineRecordingTest {

    private static final String GIT_BASH = "C:/Program Files/Git/bin/bash.exe";

    @TestFactory
    Stream<DynamicTest> exchanges() {
        URI root = URI.create(System.getProperty("golden.baseline"));
        GoldenRun run = new GoldenRun(new GoldenRun.Target() {
            public URI contextRoot() { return root; }
            public String name() { return "baseline/wave-0"; }
            public boolean resetsCheaply() { return false; }
            public void reset() { restartBaseline(); }
        }, GoldenStore.standard());
        return GoldenExchanges.all().stream().map(e -> DynamicTest.dynamicTest(e.toString(), () -> {
            Assumptions.assumeTrue(e.baselineGap().isEmpty(), () -> "the baseline can't serve it: " + e.baselineGap().get());
            Assumptions.assumeTrue(e.deviation().isEmpty(), () -> "deliberately differs from the baseline: " + e.deviation().get());
            run.check(e);
        }));
    }

    /** Stops and starts the baseline, retrying while the old process lets go of the port. */
    private static void restartBaseline() {
        String bash = new File(GIT_BASH).exists() ? GIT_BASH : "bash";
        String script = "scripts/baseline.sh stop >/dev/null 2>&1; for i in 1 2 3 4 5 6; do "
                + "scripts/baseline.sh start >/dev/null 2>&1 && exit 0; sleep 3; done; exit 1";
        try {
            Process p = new ProcessBuilder(List.of(bash, "-c", script)).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes());
            if (p.waitFor() != 0) {
                throw new IllegalStateException("Could not restart the baseline: " + out);
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
