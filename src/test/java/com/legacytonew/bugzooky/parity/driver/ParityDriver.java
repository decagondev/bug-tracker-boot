package com.legacytonew.bugzooky.parity.driver;

/**
 * One user's session against one implementation of Bugzooky: fresh cookies, nobody logged in.
 *
 * <p>A driver declares what it can do by implementing capability ports ({@link IdentityDriver},
 * {@link BugDriver}, {@link AttachmentDriver}, {@link AdminDriver}). A scenario that needs a port the
 * driver lacks is reported as <em>not covered</em>, not as a failure. A port method a driver doesn't
 * support yet throws {@link NotCovered}, with the same effect.
 */
public interface ParityDriver extends AutoCloseable {

    @Override
    default void close() {
    }
}
