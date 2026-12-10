package com.legacytonew.bugzooky.components.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.components.application.port.ComponentRepository;
import com.legacytonew.bugzooky.components.application.port.ComponentRepositoryContract;
import com.legacytonew.bugzooky.components.domain.Component;
import org.junit.jupiter.api.Test;

class InMemoryComponentRepositoryTest extends ComponentRepositoryContract {

    @Override
    protected ComponentRepository newRepository() {
        return new InMemoryComponentRepository();
    }

    @Test
    void returnsTheStoredObjectItself() {
        Component saved = repository.save(new Component("A"));

        assertThat(repository.findById(saved.getId())).containsSame(saved);
    }

    @Test
    void equalityIsByIdOnceSaved() {
        Component saved = repository.save(new Component("A"));
        Component sameId = new Component();
        sameId.setId(saved.getId());

        assertThat(sameId).isEqualTo(saved).hasSameHashCodeAs(saved);
        assertThat(new Component("x")).isNotEqualTo(new Component("x"));
        assertThat(saved).hasToString("Component 0 'A'");
    }

    @Test
    void aSavedComponentHashesByItsId() {
        Component a = repository.save(new Component("A"));
        Component b = repository.save(new Component("B"));

        assertThat(a.hashCode()).isNotEqualTo(b.hashCode());
    }

    @Test
    void aComponentIsNeverEqualToAnotherTypeOrNullAndHashesWhileUnsaved() {
        Component saved = new Component();
        saved.setId(1);
        Component unsaved = new Component();

        assertThat(saved.equals("1")).isFalse();
        assertThat(saved.equals(Integer.valueOf(1))).isFalse();
        assertThat(saved.equals(null)).isFalse();
        assertThat(unsaved.hashCode()).as("no id yet, so it hashes as itself").isEqualTo(System.identityHashCode(unsaved));
        assertThat(unsaved).isEqualTo(unsaved);
    }
}
