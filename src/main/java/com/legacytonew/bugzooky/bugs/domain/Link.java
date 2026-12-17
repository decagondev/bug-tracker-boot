package com.legacytonew.bugzooky.bugs.domain;

/**
 * A link between two bugs (W21.S4, ADR-023): {@code bugId} is a duplicate of, blocks, or is related to {@code
 * otherId}. Each bug sees it from its side ({@link #seenFrom}).
 */
public record Link(int id, int bugId, int otherId, Type type) {

    /** What a link says, as stored. */
    public enum Type {
        duplicate, blocks, related
    }

    /** How a bug sees a link, and the words its history uses, in the order a bug's links are listed. */
    public enum Kind {
        duplicateOf("Duplicate of"), duplicatedBy("Duplicated by"), blocks("Blocks"), blockedBy("Blocked by"),
        relatedTo("Related to");

        private final String words;

        Kind(String words) {
            this.words = words;
        }

        /** The kind as a bug's history shows it, with the other bug's id. */
        public String shown(int other) {
            return words + " #" + other;
        }

        /** The stored type, and whether the bug sees it from the other end. */
        public Type type() {
            return switch (this) {
                case duplicateOf, duplicatedBy -> Type.duplicate;
                case blocks, blockedBy -> Type.blocks;
                case relatedTo -> Type.related;
            };
        }

        public boolean fromTheOtherEnd() {
            return this == duplicatedBy || this == blockedBy;
        }
    }

    /** Whether the bug is one of the two this link joins. */
    public boolean joins(int bug) {
        return bugId == bug || otherId == bug;
    }

    /** How the bug sees this link: its kind from that side. The bug must be one it joins. */
    public Kind seenFrom(int bug) {
        boolean first = bugId == bug;
        return switch (type) {
            case duplicate -> first ? Kind.duplicateOf : Kind.duplicatedBy;
            case blocks -> first ? Kind.blocks : Kind.blockedBy;
            case related -> Kind.relatedTo;
        };
    }

    /** The other bug the link joins the bug to. */
    public int otherThan(int bug) {
        return bugId == bug ? otherId : bugId;
    }
}
