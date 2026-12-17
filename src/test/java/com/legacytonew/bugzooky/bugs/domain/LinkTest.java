package com.legacytonew.bugzooky.bugs.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** W21.S4 (ADR-023): a link as each bug it joins sees it. */
class LinkTest {

    @Test
    void eachBugSeesALinkFromItsSide() {
        Link duplicate = new Link(0, 3, 2, Link.Type.duplicate);
        Link blocks = new Link(1, 1, 2, Link.Type.blocks);
        Link related = new Link(2, 1, 3, Link.Type.related);

        assertThat(duplicate.seenFrom(3)).isEqualTo(Link.Kind.duplicateOf);
        assertThat(duplicate.seenFrom(2)).isEqualTo(Link.Kind.duplicatedBy);
        assertThat(blocks.seenFrom(1)).isEqualTo(Link.Kind.blocks);
        assertThat(blocks.seenFrom(2)).isEqualTo(Link.Kind.blockedBy);
        assertThat(related.seenFrom(1)).isEqualTo(Link.Kind.relatedTo);
        assertThat(related.seenFrom(3)).isEqualTo(Link.Kind.relatedTo);
        assertThat(blocks.otherThan(1)).isEqualTo(2);
        assertThat(blocks.otherThan(2)).isEqualTo(1);
        assertThat(blocks.joins(2)).isTrue();
        assertThat(blocks.joins(1)).isTrue();
        assertThat(blocks.joins(3)).isFalse();
    }

    @Test
    void eachKindHasItsTypeItsEndAndItsWords() {
        assertThat(Link.Kind.duplicateOf.type()).isEqualTo(Link.Type.duplicate);
        assertThat(Link.Kind.duplicatedBy.type()).isEqualTo(Link.Type.duplicate);
        assertThat(Link.Kind.blocks.type()).isEqualTo(Link.Type.blocks);
        assertThat(Link.Kind.blockedBy.type()).isEqualTo(Link.Type.blocks);
        assertThat(Link.Kind.relatedTo.type()).isEqualTo(Link.Type.related);
        assertThat(Link.Kind.duplicatedBy.fromTheOtherEnd()).isTrue();
        assertThat(Link.Kind.blockedBy.fromTheOtherEnd()).isTrue();
        assertThat(Link.Kind.duplicateOf.fromTheOtherEnd()).isFalse();
        assertThat(Link.Kind.blocks.fromTheOtherEnd()).isFalse();
        assertThat(Link.Kind.relatedTo.fromTheOtherEnd()).isFalse();
        assertThat(Link.Kind.duplicateOf.shown(2)).isEqualTo("Duplicate of #2");
        assertThat(Link.Kind.duplicatedBy.shown(3)).isEqualTo("Duplicated by #3");
        assertThat(Link.Kind.blocks.shown(4)).isEqualTo("Blocks #4");
        assertThat(Link.Kind.blockedBy.shown(5)).isEqualTo("Blocked by #5");
        assertThat(Link.Kind.relatedTo.shown(6)).isEqualTo("Related to #6");
    }
}
