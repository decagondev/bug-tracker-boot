package com.legacytonew.bugzooky.web.api;

import java.util.List;

/** What {@code POST /api/v1/bugs/batch} answers (W6.S5): each bug as saved, in the order of the rows. */
public record BugBatchDto(List<BugDto> bugs) {
}
