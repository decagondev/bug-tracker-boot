package com.legacytonew.bugzooky.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What every repository must do, whatever stores the data. Each port has a contract that extends this
 * one with its own queries, and each adapter's test extends that (the in-memory ones now, the database
 * ones in Wave 5), so a new adapter is right when it passes the same suite.
 *
 * <p>Only behaviour the app relies on is here. The id rules are the legacy managers' rules
 * ({@code idSequence++}, never reused, kept in a {@code TreeMap}), and the parity goldens depend on them:
 * the seeded rows are 0, 1, 2… and every option value on the forms is one of those ids.
 *
 * @param <T> the domain type
 * @param <R> the repository port
 */
public abstract class RepositoryContract<T, R> {

    protected R repository;

    /** A new, empty repository. */
    protected abstract R newRepository();

    /** A new, unsaved entity (no id) told apart from others by {@code label}. */
    protected abstract T newEntity(String label);

    protected abstract String labelOf(T entity);

    protected abstract void relabel(T entity, String label);

    protected abstract Integer idOf(T entity);

    protected abstract T save(T entity);

    protected abstract Optional<T> findById(int id);

    protected abstract List<T> findAll();

    protected abstract void deleteAll();

    @BeforeEach
    void freshRepository() {
        repository = newRepository();
    }

    @Test
    void anEmptyRepositoryHasNothing() {
        assertThat(findAll()).isEmpty();
        assertThat(findById(0)).isEmpty();
    }

    @Test
    void newRowsGetIdsFromZeroInTheOrderTheyAreSaved() {
        T a = save(newEntity("a"));
        T b = save(newEntity("b"));
        T c = save(newEntity("c"));

        assertThat(List.of(idOf(a), idOf(b), idOf(c))).containsExactly(0, 1, 2);
    }

    @Test
    void saveReturnsTheEntityWithItsIdSet() {
        T entity = newEntity("a");

        T saved = save(entity);

        assertThat(idOf(saved)).isNotNull();
        assertThat(labelOf(saved)).isEqualTo("a");
    }

    @Test
    void aSavedRowIsFoundByItsIdWithItsValues() {
        int id = idOf(save(newEntity("a")));
        save(newEntity("b"));

        assertThat(findById(id)).hasValueSatisfying(found -> assertThat(labelOf(found)).isEqualTo("a"));
        assertThat(findById(99)).isEmpty();
    }

    @Test
    void savingARowThatHasAnIdUpdatesItInPlace() {
        T a = save(newEntity("a"));
        save(newEntity("b"));

        relabel(a, "a2");
        save(a);

        assertThat(findAll()).hasSize(2);
        assertThat(findById(idOf(a))).hasValueSatisfying(found -> assertThat(labelOf(found)).isEqualTo("a2"));
    }

    @Test
    void anUpdateDoesNotUseUpAnId() {
        T a = save(newEntity("a"));
        save(a);
        save(a);

        assertThat(idOf(save(newEntity("b")))).isEqualTo(1);
    }

    @Test
    void listingsComeInIdOrder() {
        for (String label : List.of("c", "a", "b")) {
            save(newEntity(label));
        }

        assertThat(findAll()).extracting(this::idOf).containsExactly(0, 1, 2);
        assertThat(findAll()).extracting(this::labelOf).containsExactly("c", "a", "b");
    }

    @Test
    void aListingIsASnapshotThatCannotBeChanged() {
        save(newEntity("a"));
        List<T> listing = findAll();

        save(newEntity("b"));

        assertThat(listing).hasSize(1);
        assertThatThrownBy(() -> listing.add(newEntity("c"))).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void aNewRowSavedWithItsOwnIdMovesTheSequencePastIt() {
        save(newEntity("a"));
        T given = newEntity("given");
        setId(given, 5);
        save(given);

        assertThat(findById(5)).hasValueSatisfying(found -> assertThat(labelOf(found)).isEqualTo("given"));
        assertThat(idOf(save(newEntity("b")))).as("the legacy store's sequence jumps past it").isEqualTo(6);
    }

    /** Gives an unsaved entity an id, as a save naming its own id would. */
    protected abstract void setId(T entity, int id);

    @Test
    void deleteAllEmptiesItAndIdsStartAgainFromZero() {
        save(newEntity("a"));
        save(newEntity("b"));

        deleteAll();

        assertThat(findAll()).isEmpty();
        assertThat(idOf(save(newEntity("c")))).as("the test reset hook relies on this").isEqualTo(0);
    }

    @Test
    void aNullEntityIsRefused() {
        assertThatThrownBy(() -> save(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void concurrentSavesGetDistinctIds() throws Exception {
        int threads = 8;
        int each = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        Set<Integer> ids = ConcurrentHashMap.newKeySet();
        List<Future<?>> done = new ArrayList<>();
        try {
            for (int t = 0; t < threads; t++) {
                int thread = t;
                done.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < each; i++) {
                        ids.add(idOf(save(newEntity(thread + "-" + i))));
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : done) {
                f.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(ids).hasSize(threads * each);
        assertThat(findAll()).hasSize(threads * each);
    }
}
