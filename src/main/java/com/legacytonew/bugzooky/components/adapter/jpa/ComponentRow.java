package com.legacytonew.bugzooky.components.adapter.jpa;

import com.legacytonew.bugzooky.components.domain.Component;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A row of the {@code component} table (W5.S1); the domain's {@link Component} stays free of JPA. */
@Entity
@Table(name = "component")
public class ComponentRow {

    @Id
    private Integer id;

    private String name;

    /** Deleted, but still named by bugs (W5.S2, BHV-040). */
    private boolean deleted;

    protected ComponentRow() {
    }

    void markDeleted() {
        deleted = true;
    }

    static ComponentRow of(Component component) {
        ComponentRow row = new ComponentRow();
        row.id = component.getId();
        row.name = component.getName();
        return row;
    }

    Component toComponent() {
        Component component = new Component(name);
        component.setId(id);
        return component;
    }
}
