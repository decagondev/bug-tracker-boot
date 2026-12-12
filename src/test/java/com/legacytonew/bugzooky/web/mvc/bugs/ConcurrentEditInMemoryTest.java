package com.legacytonew.bugzooky.web.mvc.bugs;

import org.springframework.test.context.TestPropertySource;

/**
 * DEV-036 on the in-memory store (W5.S5), which hands out its own objects: a refused save must be refused
 * before the form touches the stored bug.
 */
@TestPropertySource(properties = "bugzooky.storage=memory")
class ConcurrentEditInMemoryTest extends ConcurrentEditTest {
}
