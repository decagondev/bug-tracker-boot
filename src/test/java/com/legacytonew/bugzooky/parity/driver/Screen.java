package com.legacytonew.bugzooky.parity.driver;

/** Where the user is, named neutrally: each driver maps its own URLs or routes to these. */
public enum Screen {
    LOGIN, REGISTER, BUG_LIST, BUG_FORM, BULK_FORM, ADMIN, EXIT,
    /** The legacy source viewer showing a file (retired by DEV-003). */
    SOURCE,
    /** A server error page (the legacy app's HTTP 500). */
    ERROR,
    /** A request the pages could never have sent, refused with HTTP 400 (DEV-010). */
    BAD_REQUEST,
    /** Not found (HTTP 404, or the SPA's not-found route). */
    NOT_FOUND
}
