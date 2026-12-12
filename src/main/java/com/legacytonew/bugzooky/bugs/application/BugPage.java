package com.legacytonew.bugzooky.bugs.application;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import java.util.List;

/** One page of the API's bug list (W6.S3): its bugs, where it is, and how many match in all. */
public record BugPage(List<Bug> items, int page, int size, long totalItems) {

    public BugPage {
        items = List.copyOf(items);
    }

    public long totalPages() {
        return (totalItems + size - 1) / size;
    }
}
