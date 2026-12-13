package com.legacytonew.bugzooky.web.api;

/** A component as a client sends it to {@code POST /api/v1/components} or {@code PUT …/{id}} (W6.S7). */
public record ComponentInput(String name) {
}
