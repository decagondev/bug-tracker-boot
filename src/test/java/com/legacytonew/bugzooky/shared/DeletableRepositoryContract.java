package com.legacytonew.bugzooky.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;

/**
 * {@link RepositoryContract} plus deleting one row, for the repositories the admin pages delete from
 * (components and people; bugs are never deleted).
 */
public abstract class DeletableRepositoryContract<T, R> extends RepositoryContract<T, R> {

    protected abstract void deleteById(int id);

    @Test
    void deletingARowRemovesOnlyThatRow() {
        int a = idOf(save(newEntity("a")));
        int b = idOf(save(newEntity("b")));

        deleteById(a);

        assertThat(findById(a)).isEmpty();
        assertThat(findAll()).extracting(this::idOf).containsExactly(b);
    }

    @Test
    void aDeletedIdIsNeverGivenOutAgain() {
        save(newEntity("a"));
        int b = idOf(save(newEntity("b")));

        deleteById(b);

        assertThat(idOf(save(newEntity("c")))).as("legacy idSequence only goes up").isEqualTo(2);
    }

    @Test
    void deletingAnIdThatIsNotThereDoesNothing() {
        save(newEntity("a"));

        assertThatCode(() -> deleteById(42)).doesNotThrowAnyException();
        assertThat(findAll()).hasSize(1);
    }

    @Test
    void anObjectStillHeldElsewhereIsUnchangedByItsDeletion() {
        T a = save(newEntity("a"));

        deleteById(idOf(a));

        assertThat(labelOf(a)).as("bugs keep pointing at a deleted component or owner (BHV-040)").isEqualTo("a");
        assertThat(idOf(a)).isNotNull();
    }
}
