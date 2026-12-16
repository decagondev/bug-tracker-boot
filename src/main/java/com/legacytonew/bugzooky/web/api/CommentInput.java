package com.legacytonew.bugzooky.web.api;

/** A new comment (W19.S3): its text, trimmed, from 1 to 4,000 characters. */
public record CommentInput(String text) {
}
