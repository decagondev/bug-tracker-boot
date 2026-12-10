package com.legacytonew.bugzooky.components.domain;

import java.util.Objects;

/** A part of the product a bug is filed against, such as "Component 0". */
public class Component {

    private Integer id;
    private String name;

    public Component() {
    }

    public Component(String name) {
        this.name = name;
    }

    public Integer getId() { return id; }

    public void setId(Integer id) { this.id = id; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    /** Same id, or the same object while unsaved. */
    @Override
    public boolean equals(Object o) {
        return o == this || (o instanceof Component other && id != null && Objects.equals(id, other.id));
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : id;
    }

    @Override
    public String toString() {
        return "Component " + id + " '" + name + "'";
    }
}
