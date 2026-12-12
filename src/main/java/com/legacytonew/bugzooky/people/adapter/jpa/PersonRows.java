package com.legacytonew.bugzooky.people.adapter.jpa;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data's access to the {@code person} table, for {@link JpaPersonRepository} only. */
public interface PersonRows extends JpaRepository<PersonRow, Integer> {

    /** As the legacy {@code PersonManager.getPerson(String)}: ignoring case, the first in id order. */
    Optional<PersonRow> findFirstByUsernameIgnoreCaseAndDeletedFalseOrderByIdAsc(String username);

    /** The rows not deleted, in id order. */
    java.util.List<PersonRow> findByDeletedFalseOrderByIdAsc();

    java.util.Optional<PersonRow> findByIdAndDeletedFalse(Integer id);
}
