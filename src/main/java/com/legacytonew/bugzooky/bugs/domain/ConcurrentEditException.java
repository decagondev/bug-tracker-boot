package com.legacytonew.bugzooky.bugs.domain;

/**
 * A save of a bug made from an older version than the stored one: someone else saved it in between
 * (W5.S5, DEV-036). Nothing is saved; the original kept whichever save came last.
 */
public class ConcurrentEditException extends RuntimeException {

    private final int bugId;

    public ConcurrentEditException(int bugId) {
        super("Bug " + bugId + " was saved by someone else since this version was read");
        this.bugId = bugId;
    }

    public int bugId() {
        return bugId;
    }
}
