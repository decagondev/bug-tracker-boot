package com.legacytonew.bugzooky.components.application;

import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.spy;

import java.util.List;

import com.legacytonew.bugzooky.components.adapter.InMemoryComponentRepository;
import com.legacytonew.bugzooky.components.application.port.ComponentRepository;
import com.legacytonew.bugzooky.components.domain.Component;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/** The admin save hands every edited row to the repository, then the deletes (BUG-030; see BugServiceSavesTest). */
class ComponentServiceSavesTest {

    private final ComponentRepository repository = spy(new InMemoryComponentRepository());
    private final ComponentService components = new ComponentService(repository);

    @Test
    void BUG030_everyRowOnTheAdminPageIsSavedThenTheTickedOnesDeleted() {
        Component existing = repository.save(new Component("Stored"));
        Component other = repository.save(new Component("Other"));
        clearInvocations(repository);
        existing.setName("Renamed");
        Component added = new Component("New");

        components.saveAndDelete(List.of(existing, added), new int[] {other.getId()});

        InOrder order = inOrder(repository);
        order.verify(repository).save(existing);
        order.verify(repository).save(added);
        order.verify(repository).deleteById(other.getId());
    }
}
