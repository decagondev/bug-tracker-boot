package com.legacytonew.bugzooky.parity.golden;

import com.legacytonew.bugzooky.parity.baseline.BaselineApp;
import java.net.URI;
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

    @TestFactory
    Stream<DynamicTest> exchanges() {
        URI root = URI.create(System.getProperty("golden.baseline"));
        GoldenRun run = new GoldenRun(new GoldenRun.Target() {
            public URI contextRoot() { return root; }
            public String name() { return "baseline/wave-0"; }
            public boolean resetsCheaply() { return false; }
            public void reset() { BaselineApp.restart(); }
        }, GoldenStore.standard());
        return GoldenExchanges.all().stream().map(e -> DynamicTest.dynamicTest(e.toString(), () -> {
            Assumptions.assumeTrue(e.baselineGap().isEmpty(), () -> "the baseline can't serve it: " + e.baselineGap().get());
            Assumptions.assumeTrue(e.deviation().isEmpty(), () -> "deliberately differs from the baseline: " + e.deviation().get());
            run.check(e);
        }));
    }
}
