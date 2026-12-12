package com.legacytonew.bugzooky.components.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.components.adapter.InMemoryComponentRepository;
import com.legacytonew.bugzooky.components.application.port.ComponentRepository;
import com.legacytonew.bugzooky.components.domain.Component;
import java.util.List;
import org.junit.jupiter.api.Test;

/** W5.S2 (BHV-040): a deleted component is gone from the service but still found for the bugs naming it. */
class ComponentServiceDeletedTest {

    private final ComponentRepository repository = new InMemoryComponentRepository();
    private final ComponentService components = new ComponentService(repository);

    @Test
    void aDeletedComponentIsFoundOnlyEvenIfDeleted() {
        int id = repository.save(new Component("Gone")).getId();
        components.saveAndDelete(List.of(), new int[] {id});

        assertThat(components.find(id)).isEmpty();
        assertThat(components.findEvenIfDeleted(id)).map(Component::getName).hasValue("Gone");
    }
}
