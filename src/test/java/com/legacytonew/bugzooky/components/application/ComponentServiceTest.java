package com.legacytonew.bugzooky.components.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.support.SeededModules;
import org.junit.jupiter.api.Test;

class ComponentServiceTest {

    private final SeededModules app = new SeededModules();
    private final ComponentService components = app.components;

    @Test
    void listsTheSeededComponentsInIdOrder() {
        assertThat(components.findAll()).extracting(Component::getId).containsExactly(0, 1, 2, 3, 4);
        assertThat(components.find(2)).hasValueSatisfying(c -> assertThat(c.getName()).isEqualTo("Component 2"));
        assertThat(components.find(99)).isEmpty();
    }

    @Test
    void theAdminSaveUpdatesCreatesAndThenDeletes() {
        Component renamed = components.find(1).orElseThrow();
        renamed.setName("Renamed");
        Component added = new Component("Brand new");

        components.saveAndDelete(List.of(renamed, added), new int[] {3, 42});

        assertThat(added.getId()).as("the next id after the seed").isEqualTo(5);
        assertThat(components.findAll()).extracting(Component::getName)
                .containsExactly("Component 0", "Renamed", "Component 2", "Component 4", "Brand new");
    }

    @Test
    void aRowThatIsEditedAndTickedIsDeletedBecauseDeletesComeLast() {
        Component edited = components.find(0).orElseThrow();
        edited.setName("Edited");

        components.saveAndDelete(List.of(edited), new int[] {0});

        assertThat(components.find(0)).isEmpty();
    }

    @Test
    void noTickedRowsMeansNothingIsDeleted() {
        components.saveAndDelete(List.of(), null);

        assertThat(components.findAll()).hasSize(5);
    }

    @Test
    void bugsKeepPointingAtADeletedComponent() {
        Bug firstBug = app.bugs.find(0).orElseThrow();

        components.saveAndDelete(List.of(), new int[] {0});

        assertThat(firstBug.getComponent().getName()).as("BHV-040").isEqualTo("Component 0");
    }
}
