package com.legacytonew.bugzooky.parity.report;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BehaviourInventoryTest {

    @Test
    void readsTheRealParityMatrix() {
        BehaviourInventory inventory = BehaviourInventory.load();

        assertThat(inventory.behaviours()).hasSize(56);
        assertThat(inventory.behaviours()).extracting(BehaviourInventory.Behaviour::id).doesNotHaveDuplicates()
                .startsWith("BHV-001").contains("BHV-049", "BHV-050", "BHV-051", "BHV-052", "BHV-053", "BHV-054", "BHV-055");
        assertThat(inventory.behaviour("BHV-001")).hasValueSatisfying(b -> {
            assertThat(b.area()).isEqualTo("Auth");
            assertThat(b.policy()).isEqualTo("Preserve");
        });
        assertThat(inventory.deviations()).hasSize(40);
        assertThat(inventory.deviations().get(0)).satisfies(d -> {
            assertThat(d.id()).isEqualTo("DEV-001");
            assertThat(d.behaviours()).containsExactly("BHV-003", "BHV-004", "BHV-005", "BHV-014");
            assertThat(d.slice()).isEqualTo("W1.S14, W3.S11");
            assertThat(d.status()).isEqualTo("Implemented");
        });
        assertThat(inventory.deviations()).extracting(BehaviourInventory.Deviation::status)
                .allMatch(s -> s.matches("Proposed|Under review|Approved|Implemented|Rejected"));
    }

    /**
     * W9.S3, the certification: every deviation is decided, and every behaviour is proven through the API
     * or the app, the two surfaces that stay, except the ones listed here, which belong to the pages and go
     * with them (W9.S4), and the one that needs a restart, proven by the PostgreSQL parity run.
     */
    @Test
    void everyDeviationIsDecidedAndEveryBehaviourIsProvenWhereItWillLive() {
        BehaviourInventory inventory = BehaviourInventory.load();

        assertThat(inventory.deviations()).allSatisfy(d -> assertThat(d.status()).as(d.id()).matches("Implemented|Rejected"));
        assertThat(inventory.behaviours()).allSatisfy(b -> assertThat(b.coverage().get("SPA")).as(b.id() + " in the app").isIn("✅", "➖"));
        assertThat(inventory.behaviours()).filteredOn(b -> !"BHV-046".equals(b.id()))
                .allSatisfy(b -> assertThat(b.coverage().get("API")).as(b.id() + " in the API").isIn("✅", "➖"));
        assertThat(inventory.behaviours())
                .filteredOn(b -> !"✅".equals(b.coverage().get("API")) && !"✅".equals(b.coverage().get("SPA")))
                .extracting(BehaviourInventory.Behaviour::id)
                .as("proven only by the pages, or only after a restart")
                .containsExactlyInAnyOrder("BHV-015", "BHV-041", "BHV-045", "BHV-048", "BHV-049", "BHV-053", "BHV-054", "BHV-056", "BHV-046");
    }

    @Test
    void shortBehaviourListsExpand() {
        assertThat(BehaviourInventory.behaviourIds("BHV-014, 039")).containsExactly("BHV-014", "BHV-039");
        assertThat(BehaviourInventory.behaviourIds("BHV-048")).containsExactly("BHV-048");
    }

    @Test
    void onlyApprovedDeviationsAreInFlux() {
        BehaviourInventory inventory = BehaviourInventory.parse(String.join("\n",
                "| BHV-001 | Auth | Something | Preserve | S1 | ⬜ | ⬜ | ⬜ | ⬜ |",
                "| DEV-001 | BHV-001 | Change | Why | W1.S14 | Approved |",
                "| DEV-002 | BHV-001 | Change | Why | W3.S7 | Proposed |",
                "| DEV-003 | BHV-001 | Change | Why | W3.S7 | Implemented |"));

        assertThat(inventory.inFluxDeviations("BHV-001")).extracting(BehaviourInventory.Deviation::id).containsExactly("DEV-001");
    }
}
