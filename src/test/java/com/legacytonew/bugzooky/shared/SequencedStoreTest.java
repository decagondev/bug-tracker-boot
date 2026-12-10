package com.legacytonew.bugzooky.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class SequencedStoreTest {

    static final class Row {
        Integer id;
        final String name;

        Row(Integer id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    private final SequencedStore<Row> store = new SequencedStore<>(r -> r.id, (r, id) -> r.id = id);

    @Test
    void newRowsGetIdsFromZeroInOrder() {
        Row a = store.save(new Row(null, "a"));
        Row b = store.save(new Row(null, "b"));

        assertThat(List.of(a.id, b.id)).containsExactly(0, 1);
        assertThat(store.nextId()).isEqualTo(2);
        assertThat(store.find(1)).containsSame(b);
    }

    @Test
    void savingWithAnIdReplacesThatRowAndKeepsTheSequenceAhead() {
        store.save(new Row(null, "a"));
        Row replacement = store.save(new Row(0, "a2"));
        store.save(new Row(7, "seven"));

        assertThat(store.find(0)).containsSame(replacement);
        assertThat(store.all()).hasSize(2);
        assertThat(store.save(new Row(null, "next")).id).as("never reuses an id at or below 7").isEqualTo(8);
    }

    @Test
    void listingsAreSortedSnapshotsThatCannotBeChanged() {
        store.save(new Row(5, "five"));
        store.save(new Row(2, "two"));
        List<Row> all = store.all();
        store.save(new Row(null, "later"));

        assertThat(all).extracting(r -> r.name).containsExactly("two", "five");
        assertThatThrownBy(() -> all.add(new Row(9, "x"))).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void deleteFirstAndClear() {
        store.save(new Row(null, "a"));
        store.save(new Row(null, "b"));
        store.delete(0);
        store.delete(42);

        assertThat(store.all()).extracting(r -> r.name).containsExactly("b");
        assertThat(store.first(r -> r.name.equals("b"))).isPresent();
        assertThat(store.first(r -> r.name.equals("a"))).isEmpty();
        assertThat(store.nextId()).as("deleting doesn't rewind the sequence").isEqualTo(2);

        store.clear();
        assertThat(store.all()).isEmpty();
        assertThat(store.save(new Row(null, "c")).id).isZero();
    }
}
