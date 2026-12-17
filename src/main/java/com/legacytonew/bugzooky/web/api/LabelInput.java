package com.legacytonew.bugzooky.web.api;

/** The body of {@code PUT /api/v1/labels/{id}} (W21.S3): the label's new name. */
public record LabelInput(String name) {
}
