package com.legacytonew.bugzooky.web.api;

import java.util.List;

/** The body of {@code POST /api/v1/notifications/read} (W22.S2): the ids to mark read, or none for all. */
public record ReadInput(List<Integer> ids) {
}
