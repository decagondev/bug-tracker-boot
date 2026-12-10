package com.legacytonew.bugzooky.components.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.components.domain.Component;
import org.junit.jupiter.api.Test;

class InMemoryComponentRepositoryTest {

    private final InMemoryComponentRepository components = new InMemoryComponentRepository();

    @Test
    void savesRenamesAndDeletes() {
        Component zero = components.save(new Component("Component 0"));
        Component one = components.save(new Component("Component 1"));
        one.setName("Renamed");
        components.save(one);
        components.deleteById(zero.getId());
        components.deleteById(42);

        assertThat(components.findAll()).extracting(Component::getName).containsExactly("Renamed");
        assertThat(components.findById(0)).isEmpty();
        assertThat(zero.getName()).as("bugs still pointing at it keep its name (BHV-040)").isEqualTo("Component 0");
        assertThat(components.save(new Component("next")).getId()).isEqualTo(2);
    }

    @Test
    void equalityIsByIdOnceSaved() {
        Component saved = components.save(new Component("A"));
        Component sameId = new Component();
        sameId.setId(saved.getId());

        assertThat(sameId).isEqualTo(saved).hasSameHashCodeAs(saved);
        assertThat(new Component("x")).isNotEqualTo(new Component("x"));
        assertThat(saved).hasToString("Component 0 'A'");
    }
}
