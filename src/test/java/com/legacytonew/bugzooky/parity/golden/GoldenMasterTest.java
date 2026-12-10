package com.legacytonew.bugzooky.parity.golden;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.legacytonew.bugzooky.parity.report.BehaviourInventory;
import com.legacytonew.bugzooky.support.LegacySourceViewerResources;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.WebClient;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * G3: every golden-master exchange against the app this build starts, compared with the files
 * recorded from {@code baseline/wave-0}. {@code -Dgolden.update=true} rewrites the files that differ;
 * a commit that changes them needs a deviation-ledger change too (GR-04,
 * {@code scripts/CheckGoldenApproval.java}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles(TestResetController.PROFILE)
@Import(LegacySourceViewerResources.class)
class GoldenMasterTest {

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path}")
    private String contextPath;

    @TestFactory
    Stream<DynamicTest> exchanges() {
        URI root = URI.create("http://localhost:" + port + contextPath);
        GoldenRun run = new GoldenRun(new GoldenRun.Target() {
            public URI contextRoot() { return root; }
            public String name() { return "HEAD"; }
            public boolean resetsCheaply() { return true; }
            public void reset() {
                Page reset = new WebClient(root).post(TestResetController.PATH);
                assertThat(reset.status()).as("reset hook").isEqualTo(204);
            }
        }, GoldenStore.standard());
        return GoldenExchanges.all().stream().map(e -> DynamicTest.dynamicTest(e.toString(), () -> run.check(e)));
    }

    @Test
    void everyDeviatingExchangeNamesAnImplementedDeviationForItsBehaviour() {
        var ledger = BehaviourInventory.load().deviations();
        for (GoldenExchange e : GoldenExchanges.all()) {
            e.deviation().ifPresent(dev -> assertThat(ledger)
                    .as("%s deviates by %s", e.id(), dev)
                    .anySatisfy(d -> {
                        assertThat(d.id()).isEqualTo(dev);
                        assertThat(d.status()).isEqualTo("Implemented");
                        assertThat(d.behaviours()).contains(e.behaviours().get(0));
                    }));
        }
    }

    @Test
    void everySiteWideChangeIsAnImplementedDeviation() {
        var ledger = BehaviourInventory.load().deviations();
        for (SiteWideDeviations.Change change : SiteWideDeviations.ALL) {
            assertThat(ledger).as(change.deviation()).anySatisfy(d -> {
                assertThat(d.id()).isEqualTo(change.deviation());
                assertThat(d.status()).isEqualTo("Implemented");
            });
        }
    }

    @Test
    void exchangeIdsAreUnique() {
        assertThat(GoldenExchanges.all()).extracting(GoldenExchange::id).doesNotHaveDuplicates();
    }

    @Test
    void everyGoldenFileBelongsToAnExchange() {
        Set<String> ids = GoldenExchanges.all().stream().map(GoldenExchange::id).collect(Collectors.toSet());
        assertThat(GoldenStore.standard().ids()).as("golden files without an exchange").isSubsetOf(ids);
    }

    @Test
    void theMatrixGoldenColumnMarksExactlyTheBehavioursWithAnExchange() {
        Set<String> covered = GoldenExchanges.all().stream().flatMap(e -> e.behaviours().stream())
                .collect(Collectors.toCollection(TreeSet::new));
        Set<String> marked = BehaviourInventory.load().behaviours().stream()
                .filter(b -> "✅".equals(b.coverage().get("Golden"))).map(BehaviourInventory.Behaviour::id)
                .collect(Collectors.toCollection(TreeSet::new));
        assertThat(marked).isEqualTo(covered);
    }
}
