package com.legacytonew.bugzooky.web.api;

import java.util.List;

/** The body of {@code PUT /api/v1/bugs/{id}/labels} (W21.S1): the bug's labels, all of them. */
public record LabelsInput(List<String> labels) {
}
