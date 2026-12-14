package com.legacytonew.bugzooky.testsupport;

import com.legacytonew.bugzooky.web.security.PublicEndpoint;
import com.legacytonew.bugzooky.bootstrap.DevDataSeeder;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /__test/reset} puts the data back to its seed state, so every test scenario starts from
 * the same data: it empties the repositories and runs the {@link DevDataSeeder} again, so ids restart
 * at 0 and the next new bug is 5, as on a fresh start.
 *
 * <p>Exists <b>only</b> in the {@code test} profile. In any other profile the bean isn't created and
 * the URL is a 404. Guardrail GR-12 ({@code ResetHookProfileGuardTest}) proves it.
 */
@RestController
@PublicEndpoint // the test harness resets before it logs in
@Profile(TestResetController.PROFILE)
public class TestResetController {

    public static final String PROFILE = "test";
    public static final String PATH = "/__test/reset";

    private final DevDataSeeder seeder;

    public TestResetController(DevDataSeeder seeder) {
        this.seeder = seeder;
    }

    @PostMapping(PATH)
    public ResponseEntity<Void> reset() {
        seeder.reseed();
        return ResponseEntity.noContent().build();
    }
}
