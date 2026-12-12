package com.legacytonew.bugzooky.web.api;

import java.util.List;

/** The body of {@code POST /api/v1/bugs/batch} (W6.S5): from 1 to {@value BugInputs#BATCH_MAX} rows. */
public record BugBatchInput(List<BulkBugInput> bugs) {
}
