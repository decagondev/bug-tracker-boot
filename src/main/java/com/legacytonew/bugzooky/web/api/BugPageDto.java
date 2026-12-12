package com.legacytonew.bugzooky.web.api;

import java.util.List;

/** A page of the API's bug list (W6.S3): its bugs, its place, and how many match in all. */
public record BugPageDto(List<BugSummaryDto> items, int page, int size, long totalItems, long totalPages) {
}
