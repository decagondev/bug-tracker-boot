package com.legacytonew.bugzooky.bugs.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** W22.S1: watching choices in memory, one per person on a bug, the latest kept. */
class InMemoryWatchStoreTest {

    private final InMemoryWatchStore store = new InMemoryWatchStore();

    @Test
    void keepsTheLatestChoiceOfEachPersonOnEachBug() {
        store.choose(1, 0, true);
        store.choose(1, 2, false);
        store.choose(1, 0, false);
        store.choose(2, 0, true);

        assertThat(store.choices(1)).isEqualTo(Map.of(0, false, 2, false));
        assertThat(store.choices(2)).isEqualTo(Map.of(0, true));
        assertThat(store.choices(3)).isEmpty();
    }

    @Test
    void deleteAllEmptiesIt() {
        store.choose(1, 0, true);

        store.deleteAll();

        assertThat(store.choices(1)).isEmpty();
    }
}
