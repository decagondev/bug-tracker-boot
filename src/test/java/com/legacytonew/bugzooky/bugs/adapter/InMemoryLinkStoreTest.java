package com.legacytonew.bugzooky.bugs.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.domain.Link;
import org.junit.jupiter.api.Test;

/** W21.S4: links in memory, as the database keeps them: ids from 0, found from either bug. */
class InMemoryLinkStoreTest {

    private final InMemoryLinkStore store = new InMemoryLinkStore();

    @Test
    void addsLinksWithIdsFromZeroFoundFromEitherBugAndDeletesThem() {
        Link blocks = store.add(1, 2, Link.Type.blocks);
        Link related = store.add(3, 1, Link.Type.related);

        assertThat(blocks.id()).isZero();
        assertThat(store.of(1)).containsExactly(blocks, related);
        assertThat(store.of(2)).containsExactly(blocks);
        assertThat(store.of(4)).isEmpty();
        assertThat(store.all()).containsExactly(blocks, related);
        store.delete(blocks.id());
        assertThat(store.of(1)).containsExactly(related);
    }

    @Test
    void deleteAllEmptiesItAndIdsStartAgainFromZero() {
        store.add(1, 2, Link.Type.blocks);

        store.deleteAll();

        assertThat(store.of(1)).isEmpty();
        assertThat(store.add(1, 2, Link.Type.related).id()).isZero();
    }
}
