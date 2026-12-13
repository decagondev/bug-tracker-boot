package com.legacytonew.bugzooky.web.api;

/** What a client sends to {@code POST /api/v1/auth/login} (W6.S8). */
public record LoginInput(String username, String password) {
}
