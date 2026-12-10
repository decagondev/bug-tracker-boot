package com.legacytonew.bugzooky.parity.driver;

/**
 * Form fields, named neutrally. Each driver maps them to its own form: {@code bug.percentComplete}
 * in HTML, {@code /percentComplete} in an API problem, a labelled input in the SPA.
 */
public enum Field {
    USERNAME, PASSWORD, CONFIRM_PASSWORD, FIRST_NAME, LAST_NAME, EMAIL,
    SHORT_DESCRIPTION, LONG_DESCRIPTION, COMPONENT, OWNER, PRIORITY, STATUS, DUE_DATE, PERCENT_COMPLETE,
    COMPONENT_NAME
}
