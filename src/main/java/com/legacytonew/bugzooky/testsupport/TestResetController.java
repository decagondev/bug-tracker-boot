package com.legacytonew.bugzooky.testsupport;

import net.sourceforge.stripes.examples.bugzooky.biz.BugManager;
import net.sourceforge.stripes.examples.bugzooky.biz.ComponentManager;
import net.sourceforge.stripes.examples.bugzooky.biz.PersonManager;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /__test/reset} puts the legacy in-memory data back to its seed state, so every test
 * scenario starts from the same data.
 *
 * <p>Exists <b>only</b> in the {@code test} profile. In any other profile the bean isn't created and
 * the URL is a 404. Guardrail GR-12 ({@code ResetHookProfileGuardTest}) proves it.
 *
 * <p>The seed is captured when this bean is created, during startup and before the first request.
 */
@RestController
@Profile(TestResetController.PROFILE)
public class TestResetController {

    public static final String PROFILE = "test";
    public static final String PATH = "/__test/reset";

    private final LegacyStateSnapshot seed;

    public TestResetController() {
        // ComponentManager and PersonManager first: BugManager's initialiser reads them.
        this.seed = LegacyStateSnapshot.capture(ComponentManager.class, PersonManager.class, BugManager.class);
    }

    @PostMapping(PATH)
    public ResponseEntity<Void> reset() {
        seed.restore();
        return ResponseEntity.noContent().build();
    }
}
