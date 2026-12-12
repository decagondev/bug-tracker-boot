package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.components.domain.Component;

/** A component as the API shows it (W6.S2). */
public record ComponentDto(int id, String name) {

    static ComponentDto of(Component component) {
        return new ComponentDto(component.getId(), component.getName());
    }
}
