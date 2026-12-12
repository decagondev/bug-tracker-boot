package com.legacytonew.bugzooky.parity.report;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BehaviourInventoryTest {

    @Test
    void readsTheRealParityMatrix() {
        BehaviourInventory inventory = BehaviourInventory.load();

        assertThat(inventory.behaviours()).hasSize(55);
        assertThat(inventory.behaviours()).extracting(BehaviourInventory.Behaviour::id).doesNotHaveDuplicates()
                .startsWith("BHV-001").contains("BHV-049", "BHV-050", "BHV-051", "BHV-052", "BHV-053", "BHV-054", "BHV-055");
        assertThat(inventory.behaviour("BHV-001")).hasValueSatisfying(b -> {
            assertThat(b.area()).isEqualTo("Auth");
            assertThat(b.policy()).isEqualTo("Preserve");
        });
        assertThat(inventory.deviations()).hasSize(31);
        assertThat(inventory.deviations().get(0)).satisfies(d -> {
            assertThat(d.id()).isEqualTo("DEV-001");
            assertThat(d.behaviours()).containsExactly("BHV-003", "BHV-004", "BHV-005", "BHV-014");
            assertThat(d.slice()).isEqualTo("W1.S14, W3.S11");
            assertThat(d.status()).isEqualTo("Implemented");
        });
        assertThat(inventory.deviations()).extracting(BehaviourInventory.Deviation::status)
                .allMatch(s -> s.matches("Proposed|Under review|Approved|Implemented|Rejected"));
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
