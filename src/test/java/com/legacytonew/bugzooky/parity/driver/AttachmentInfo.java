package com.legacytonew.bugzooky.parity.driver;

/**
 * An attachment as listed on the bug form: name, size in bytes, and the short preview. The preview is
 * as stored (the first 30 bytes as text, newlines kept), or {@code [Binary File]}.
 */
public record AttachmentInfo(String name, long size, String preview) { }
