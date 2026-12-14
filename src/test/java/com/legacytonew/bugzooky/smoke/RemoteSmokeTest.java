package com.legacytonew.bugzooky.smoke;

import java.net.URI;

import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * The smoke checks against an already running instance, named by {@code -Dsmoke.baseUrl} (the
 * context root, e.g. {@code http://localhost:8080/examples}). Skipped when it isn't set. Run it with
 * {@code scripts/smoke.ps1} or {@code scripts/smoke.sh}; {@code -Dsmoke.readOnly=true} skips S7/S8.
 * It logs in as the account the environment names ({@link SmokeAccount}), or the seed user.
 */
@EnabledIfSystemProperty(named = RemoteSmokeTest.BASE_URL, matches = "https?://.+")
class RemoteSmokeTest extends SmokeChecks {

    static final String BASE_URL = "smoke.baseUrl";
    static final String READ_ONLY = "smoke.readOnly";

    @Override
    protected URI target() {
        return URI.create(System.getProperty(BASE_URL).replaceAll("/+$", ""));
    }

    @Override
    protected boolean writesAllowed() {
        return !Boolean.getBoolean(READ_ONLY);
    }

    @Override
    protected SmokeAccount account() {
        return SmokeAccount.from(System.getenv());
    }
}
