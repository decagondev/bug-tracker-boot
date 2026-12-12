package com.legacytonew.bugzooky.bugs.adapter.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data's access to the {@code bug} table, for {@link JpaBugRepository} only. */
public interface BugRows extends JpaRepository<BugRow, Integer> {
}
