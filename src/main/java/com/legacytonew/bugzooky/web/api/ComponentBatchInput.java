package com.legacytonew.bugzooky.web.api;

import java.util.List;

/**
 * The body of {@code POST /api/v1/components/batch} (W6.S10): the admin page's save, all or nothing
 * (BHV-038). Each row in {@code save} renames the component with its id, or adds one when it has none;
 * then the components in {@code delete} are deleted.
 */
public record ComponentBatchInput(List<ComponentChange> save, List<Integer> delete) {

    /** A component to rename (with its id) or add (without one). */
    public record ComponentChange(Integer id, String name) {
    }
}
