package com.legacytonew.bugzooky.parity.driver;

/** An attachment as listed on the bug form: name, size in bytes, and the short preview. */
public record AttachmentInfo(String name, long size, String preview) { }
