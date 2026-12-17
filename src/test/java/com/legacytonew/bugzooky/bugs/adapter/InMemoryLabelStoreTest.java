package com.legacytonew.bugzooky.bugs.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.domain.Label;
import java.util.List;
import org.junit.jupiter.api.Test;

/** W21.S1: the labels in memory, as the database keeps them: ids from 0, each bug's labels set together. */
class InMemoryLabelStoreTest {

    private final InMemoryLabelStore store = new InMemoryLabelStore();

    @Test
    void addsLabelsWithIdsFromZeroAndSetsABugsLabelsTogether() {
        Label ui = store.add("ui");
        Label login = store.add("Login");

        store.set(2, List.of(ui.id(), login.id()));
        store.set(3, List.of(login.id()));
        store.set(4, List.of());

        assertThat(store.all()).containsExactly(new Label(0, "ui"), new Label(1, "Login"));
        assertThat(store.of(2)).containsExactly(ui, login);
        assertThat(store.of(9)).isEmpty();
        assertThat(store.byBug()).containsOnlyKeys(2, 3);
        assertThat(store.byBug().get(3)).containsExactly(login);
        store.set(2, List.of(login.id()));
        assertThat(store.of(2)).containsExactly(login);
    }

    @Test
    void renamesALabelAndDeletesOneFromTheListAndEveryBugKeepingItsIdUnused() {
        Label ui = store.add("ui");
        Label login = store.add("Login");
        store.set(2, List.of(ui.id(), login.id()));

        store.rename(ui.id(), "Interface");
        store.delete(login.id());

        assertThat(store.all()).containsExactly(new Label(0, "Interface"));
        assertThat(store.of(2)).containsExactly(new Label(0, "Interface"));
        assertThat(store.add("Next").id()).isEqualTo(2);
    }

    @Test
    void deleteAllEmptiesItAndIdsStartAgainFromZero() {
        store.set(2, List.of(store.add("Gone").id()));

        store.deleteAll();

        assertThat(store.all()).isEmpty();
        assertThat(store.byBug()).isEmpty();
        assertThat(store.add("Again").id()).isZero();
    }
}
