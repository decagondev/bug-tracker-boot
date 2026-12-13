package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W6.S8: the SPA's own login. {@code POST /api/v1/auth/login}, {@code /logout} and {@code /register}, and
 * {@code GET /auth/me}, on the session the pages use. The CSRF token is in the {@code XSRF-TOKEN} cookie,
 * which the app's own scripts can read and send back as the {@code X-XSRF-TOKEN} header; another site can
 * do neither. Every write needs it, the login and registration included (login CSRF).
 */
class AuthApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String AUTH = ApiPaths.BASE + "/auth";

    private static JsonNode json(Page page) {
        return JSON.readTree(page.body());
    }

    private static void assertProblem(Page page, int status) {
        assertThat(page.status()).as(page.body()).isEqualTo(status);
        assertThat(page.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
    }

    private static List<String> fields(Page refused) {
        assertProblem(refused, 400);
        return json(refused).get("errors").valueStream().map(e -> e.get("field").asString()).toList();
    }

    private Page login(String username, String password) {
        return web.json("POST", AUTH + "/login", """
                {"username": "%s", "password": "%s"}""".formatted(username, password));
    }

    @Test
    void theCsrfTokenIsACookieTheAppsScriptsCanRead() {
        Page me = web.get(AUTH + "/me");

        assertProblem(me, 401);
        assertThat(web.cookieDetails("XSRF-TOKEN")).hasValueSatisfying(c -> {
            assertThat(c.isHttpOnly()).as("the app's scripts can read it").isFalse();
            assertThat(c.getPath()).isEqualTo("/examples");
        });
        assertThat(web.cookie("XSRF-TOKEN")).isPresent();
    }

    @Test
    void aLoginStartsASessionWithANewIdAndANewToken() {
        web.get(AUTH + "/me");
        String tokenBefore = web.cookie("XSRF-TOKEN").orElseThrow();
        String sessionBefore = web.cookie("JSESSIONID").orElse("none");

        Page in = login("Scooby", "scooby");

        assertThat(in.status()).as(in.body()).isEqualTo(200);
        assertThat(json(in).get("username").asString()).isEqualTo("scooby");
        assertThat(in.body()).doesNotContain("password");
        assertThat(web.cookie("XSRF-TOKEN")).isPresent().get().isNotEqualTo(tokenBefore);
        assertThat(web.cookie("JSESSIONID")).isPresent().get().isNotEqualTo(sessionBefore);
        assertThat(web.cookieDetails("JSESSIONID")).as("the session stays out of scripts' reach")
                .hasValueSatisfying(c -> assertThat(c.isHttpOnly()).isTrue());
        assertThat(json(web.get(AUTH + "/me")).get("id").asInt()).isZero();
        assertThat(web.get(ApiPaths.BASE + "/bugs").status()).isEqualTo(200);
        assertThat(web.get("/bugs").status()).as("the pages share the session").isEqualTo(200);
    }

    @Test
    void aWrongLoginIsOne401MessageForAnUnknownNameOrAWrongPassword() {
        Page unknown = login("nobody", "whatever");
        Page wrong = login("scooby", "wrong!");

        assertProblem(unknown, 401);
        assertProblem(wrong, 401);
        assertThat(json(unknown).get("detail")).isEqualTo(json(wrong).get("detail"));
        assertThat(unknown.body()).doesNotContain("nobody");
        assertProblem(web.get(AUTH + "/me"), 401);
        assertThat(fields(web.json("POST", AUTH + "/login", "{\"username\": \" \"}"))).containsExactly("username", "password");
    }

    @Test
    void aLoginOrRegistrationNeedsTheCsrfHeader() {
        assertThat(web.jsonWithoutToken("POST", AUTH + "/login", "{\"username\": \"scooby\", \"password\": \"scooby\"}")
                .status()).isEqualTo(403);
        assertProblem(web.get(AUTH + "/me"), 401);
        assertThat(web.jsonWithoutToken("POST", AUTH + "/register", registration("forged", "secret", "secret")).status())
                .isEqualTo(403);
    }

    @Test
    void theTokenWorksAsTheCookieHoldsItOrAsThePagesMaskIt() {
        web.get(AUTH + "/me");

        Page raw = web.jsonWithToken("POST", AUTH + "/login", "{\"username\": \"scooby\", \"password\": \"scooby\"}",
                web.cookie("XSRF-TOKEN").orElseThrow());
        assertThat(raw.status()).as(raw.body()).isEqualTo(200);
        Page masked = web.jsonWithToken("POST", AUTH + "/logout", "", web.csrfToken());
        assertThat(masked.status()).as(masked.body()).isEqualTo(204);
        assertThat(web.jsonWithToken("POST", AUTH + "/login", "{\"username\": \"scooby\", \"password\": \"scooby\"}",
                "not-the-token").status()).isEqualTo(403);
    }

    @Test
    void aLogoutEndsTheSessionAndItsToken() {
        assertThat(login("scooby", "scooby").status()).isEqualTo(200);
        String oldToken = web.cookie("XSRF-TOKEN").orElseThrow();

        Page out = web.json("POST", AUTH + "/logout", "");

        assertThat(out.status()).as(out.body()).isEqualTo(204);
        assertProblem(web.get(AUTH + "/me"), 401);
        assertProblem(web.get(ApiPaths.BASE + "/bugs"), 401);
        assertThat(web.cookie("XSRF-TOKEN")).isPresent().get().isNotEqualTo(oldToken);
        assertThat(web.json("POST", AUTH + "/logout", "").status()).as("logging out twice is fine").isEqualTo(204);
    }

    private static String registration(String username, String password, String confirm) {
        return """
                {"username": "%s", "firstName": "Fred", "lastName": "Jones", "password": "%s", "confirmPassword": "%s"}"""
                .formatted(username, password, confirm);
    }

    @Test
    void registeringAddsThePersonAndLogsThemIn() {
        Page registered = web.json("POST", AUTH + "/register", registration("freddy", " secret ", " secret "));

        assertThat(registered.status()).as(registered.body()).isEqualTo(201);
        assertThat(registered.location()).hasValue("/examples" + ApiPaths.BASE + "/people/6");
        assertThat(json(registered).get("username").asString()).isEqualTo("freddy");
        assertThat(json(web.get(AUTH + "/me")).get("username").asString()).isEqualTo("freddy");
        startNewSession();
        assertThat(login("freddy", "secret").status()).as("the password is trimmed, as on the page").isEqualTo(200);
    }

    @Test
    void registrationHasThePagesRules() {
        Page refused = web.json("POST", AUTH + "/register", """
                {"username": "abcd", "firstName": " ", "lastName": "%s", "password": "four", "confirmPassword": "fou"}"""
                .formatted("x".repeat(51)));

        assertThat(fields(refused)).containsExactly("username", "firstName", "lastName", "password", "confirmPassword");
        assertThat(fields(web.json("POST", AUTH + "/register", registration("Shaggy", "secret", "secret"))))
                .containsExactly("username");
        assertThat(fields(web.json("POST", AUTH + "/register", registration("freddy", "secret", "secreT"))))
                .containsExactly("confirmPassword");
        assertThat(fields(web.json("POST", AUTH + "/register", registration("x".repeat(21), "p".repeat(21), "p".repeat(21)))))
                .containsExactly("username", "password", "confirmPassword");
        assertProblem(web.get(AUTH + "/me"), 401);
        assertThat(web.json("POST", AUTH + "/register", registration("x".repeat(20), "p".repeat(20), "p".repeat(20)))
                .status()).isEqualTo(201);
        startNewSession();
        assertThat(web.json("POST", AUTH + "/register", registration("abcde", "five5", "five5")).status()).isEqualTo(201);
    }

    /** W8.S7: the app's first registration step asks whether its names and username would do, saving nothing. */
    @Test
    void registrationsFirstStepCanBeCheckedOnItsOwn() {
        String check = AUTH + "/register/check";
        Page fine = web.json("POST", check, """
                {"username": " freddy ", "firstName": "Fred", "lastName": "Jones"}""");
        assertThat(fine.status()).as(fine.body()).isEqualTo(204);
        assertThat(web.json("POST", check, """
                {"username": "abcde", "firstName": "F", "lastName": "%s"}""".formatted("x".repeat(50))).status())
                .isEqualTo(204);

        assertThat(fields(web.json("POST", check, "{}"))).containsExactly("username", "firstName", "lastName");
        assertThat(fields(web.json("POST", check, """
                {"username": "abcd", "firstName": "Fred", "lastName": "%s"}""".formatted("x".repeat(51)))))
                .containsExactly("username", "lastName");
        Page taken = web.json("POST", check, """
                {"username": "Shaggy", "firstName": "Fred", "lastName": "Jones", "password": "ignored"}""");
        assertThat(fields(taken)).containsExactly("username");
        assertThat(json(taken).get("errors").get(0).get("message").asString()).isEqualTo("is already taken: Shaggy");

        assertProblem(web.get(AUTH + "/me"), 401);
        assertThat(login("freddy", "secret").status()).as("nothing was saved").isEqualTo(401);
    }

    @Test
    void swaggerUiSendsTheTokenSoTryItOutCanWrite() {
        Page initializer = web.get("/swagger-ui/swagger-initializer.js");

        assertThat(initializer.status()).isEqualTo(200);
        assertThat(initializer.body()).as("springdoc's request interceptor reads the cookie into the header")
                .contains("requestInterceptor").contains("XSRF-TOKEN").contains("X-XSRF-TOKEN");
    }
}
