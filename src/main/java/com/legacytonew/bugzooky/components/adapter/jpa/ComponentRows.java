package com.legacytonew.bugzooky.components.adapter.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data's access to the {@code component} table, for {@link JpaComponentRepository} only. */
public interface ComponentRows extends JpaRepository<ComponentRow, Integer> {

    /** The rows not deleted, in id order. */
    java.util.List<ComponentRow> findByDeletedFalseOrderByIdAsc();

    java.util.Optional<ComponentRow> findByIdAndDeletedFalse(Integer id);
}
