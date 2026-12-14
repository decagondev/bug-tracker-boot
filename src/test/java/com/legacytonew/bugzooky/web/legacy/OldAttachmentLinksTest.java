package com.legacytonew.bugzooky.web.legacy;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.web.api.ApiPaths;
import org.junit.jupiter.api.Test;

/**
 * The address the pages linked an attachment at, {@code /attachment/{bug}/{index}} (BHV-048), kept
 * working (ADR-005, W9.S5): the file itself for someone logged in, the app's login for anyone else.
 */
class OldAttachmentLinksTest extends BugzookyWebTest {

    @Test
    void someoneLoggedInGetsTheFileFromTheApi() {
        loginAsScooby();
        assertThat(web.upload(ApiPaths.BASE + "/bugs/1/attachments", "file", "notes.txt", "text/plain", "hello".getBytes(), true)
                .status()).isEqualTo(201);

        Page link = web.get("/attachment/1/0");

        assertThat(link.status()).as("not for good: the answer depends on who asks").isEqualTo(302);
        assertThat(link.location()).hasValue(web.resolve(ApiPaths.BASE + "/bugs/1/attachments/0").toString());
        Page file = web.get(link.location().orElseThrow());
        assertThat(file.status()).isEqualTo(200);
        assertThat(file.body()).isEqualTo("hello");
    }

    @Test
    void someoneNotLoggedInIsSentToTheAppsLoginAndThenToTheBug() {
        Page link = web.get("/attachment/1/0");

        assertThat(link.status()).isEqualTo(302);
        assertThat(link.location()).hasValue(web.resolve("/app/login").toString() + "?next=/bugs/1");
    }

    @Test
    void anAddressThatNamesNoNumbersIsNotFound() {
        loginAsScooby();

        assertThat(web.get("/attachment/one/0").status()).isEqualTo(404);
        Page crafted = web.get("/attachment/1/..%2F..%2Fauth%2Fme");
        assertThat(crafted.status()).as(crafted.toString()).isEqualTo(400);
        assertThat(web.get("/attachment/1").status()).isEqualTo(404);
    }

    @Test
    void nothingAnswersAPostThere() {
        loginAsScooby();

        assertThat(web.post("/attachment/1/0").status()).isEqualTo(405);
    }
}
