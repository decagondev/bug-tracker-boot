package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.application.LabelService;

/** A label as the API lists it (W21.S1): its name and how many bugs have it. */
public record LabelDto(int id, String name, int bugs) {

    static LabelDto of(LabelService.Use use) {
        return new LabelDto(use.label().id(), use.label().name(), use.bugs());
    }
}
