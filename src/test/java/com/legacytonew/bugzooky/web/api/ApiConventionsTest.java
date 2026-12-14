package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.junit.jupiter.api.Test;

/**
 * W6.S1: the API lives under {@code /api/v1}, answers JSON, reports every error as an RFC 9457 problem
 * ({@code application/problem+json}) rather than a page or a redirect, and documents itself in OpenAPI.
 */
class ApiConventionsTest extends BugzookyWebTest {

    @Test
    void theIndexNamesTheVersionAndWhereTheContractIs() {
        loginAsScooby();

        Page index = web.get(ApiPaths.BASE);

        assertThat(index.status()).isEqualTo(200);
        assertThat(index.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/json"));
        assertThat(index.body()).contains("\"version\":\"v1\"").contains("/examples" + ApiPaths.OPENAPI)
                .contains("\"docs\":\"/examples" + ApiPaths.DOCS + "\"");
    }

    @Test
    void someoneNotLoggedInGetsA401ProblemNotTheLoginPage() {
        Page refused = web.get(ApiPaths.BASE);

        assertThat(refused.status()).isEqualTo(401);
        assertThat(refused.location()).isEmpty();
        assertThat(refused.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        assertThat(refused.body()).contains("\"status\":401").contains("\"title\":\"Unauthorized\"")
                .contains("\"instance\":\"/examples" + ApiPaths.BASE + "\"");
    }

    /** W6.S6: a request whose parameters can't be read is a 400 problem on the API, not the pages' HTML page. */
    @Test
    void unreadableParametersAreA400Problem() {
        loginAsScooby();

        Page refused = web.post(ApiPaths.BASE + "/bugs/batch", "bugs=100%");

        assertThat(refused.status()).as(refused.body()).isEqualTo(400);
        assertThat(refused.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        assertThat(refused.body()).contains("can't be read");
        Page elsewhere = web.post("/bugzooky/BugList.action", "bugs=100%");
        assertThat(elsewhere.status()).as("outside the API: the bare status").isEqualTo(400);
        assertThat(elsewhere.header("Content-Type").orElse("")).doesNotContain("problem");
    }

    @Test
    void anAddressNothingAnswersIsA404Problem() {
        loginAsScooby();

        Page missing = web.get(ApiPaths.BASE + "/no-such-thing");

        assertThat(missing.status()).isEqualTo(404);
        assertThat(missing.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        assertThat(missing.body()).contains("\"status\":404").contains("\"title\":\"Not Found\"");
    }

    @Test
    void aMethodTheResourceDoesNotTakeIsA405Problem() {
        loginAsScooby();

        Page refused = web.json("POST", ApiPaths.BASE, "{}");

        assertThat(refused.status()).as(refused.body()).isEqualTo(405);
        assertThat(refused.header("Allow")).hasValue("GET");
        Page put = web.json("PUT", ApiPaths.BASE + "/bugs", "{}");
        assertThat(put.status()).as(put.body()).isEqualTo(405);
        assertThat(put.header("Allow")).hasValue("GET, POST");
        assertThat(web.json("DELETE", ApiPaths.BASE + "/bugs/1/attachments/0", "").header("Allow")).hasValue("GET");
        assertThat(refused.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
    }

    @Test
    void theOpenApiContractIsPublicAndDescribesOnlyTheApi() {
        Page contract = web.get(ApiPaths.OPENAPI);

        assertThat(contract.status()).isEqualTo(200);
        assertThat(contract.body()).contains("\"openapi\":\"3.").contains("\"" + "/api/v1\"")
                .doesNotContain("/bugs/form").doesNotContain("\"/login\"") // the page; /api/v1/auth/login is the API's (W6.S8)
                .doesNotContain(TestResetController.PATH); // the test profile's hook is JSON too, but not the API's
    }

    @Test
    void anAddressOutsideTheApiIsNotAnsweredWithAProblem() {
        Page page = web.get("/bugs");

        assertThat(page.status()).as("a page's old address leads to the app (W9.S4), for good (W9.S5)").isEqualTo(301);
        assertThat(page.location()).hasValueSatisfying(l -> assertThat(l).endsWith("/app/bugs"));
        assertThat(page.header("Content-Type").orElse("")).doesNotContain("problem");
    }
}
