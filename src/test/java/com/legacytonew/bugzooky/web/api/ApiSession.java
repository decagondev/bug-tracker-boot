package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import io.restassured.RestAssured;
import io.restassured.filter.Filter;
import io.restassured.http.ContentType;
import io.restassured.http.Cookie;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * A REST Assured client of the API as the SPA uses it (W6.S9): it keeps the cookies a browser would (the
 * session and the CSRF token), sends the token's value in {@code X-XSRF-TOKEN} on every request, and holds
 * every answer to the contract, recording which documented answer it was.
 */
final class ApiSession {

    private final String baseUri;
    private final OpenApiContract contract;
    private final Set<OpenApiContract.Answer> seen;
    private final Map<String, String> cookies = new LinkedHashMap<>();

    ApiSession(String baseUri, OpenApiContract contract, Set<OpenApiContract.Answer> seen) {
        this.baseUri = baseUri;
        this.contract = contract;
        this.seen = seen;
    }

    /** A request with this session's cookies and its CSRF token in the header, as the SPA sends it. */
    RequestSpecification request() {
        RequestSpecification request = withoutToken();
        String token = cookies.get("XSRF-TOKEN");
        return token == null ? request : request.header("X-XSRF-TOKEN", token);
    }

    /** A request with this session's cookies but no token header, as another site's form would send it. */
    RequestSpecification withoutToken() {
        return RestAssured.given().baseUri(baseUri).urlEncodingEnabled(true).cookies(cookies)
                .filter(keepCookies()).filter(holdToContract()).contentType(ContentType.JSON);
    }

    /** Gets a CSRF token as a page load would: any answer sets the cookie. */
    ApiSession withToken() {
        if (!cookies.containsKey("XSRF-TOKEN")) {
            request().get(ApiPaths.BASE + "/auth/me");
        }
        assertThat(cookies).containsKey("XSRF-TOKEN");
        return this;
    }

    ApiSession logIn(String username, String password) {
        withToken();
        Response login = request().body(Map.of("username", username, "password", password))
                .post(ApiPaths.BASE + "/auth/login");
        assertThat(login.statusCode()).as(login.asString()).isEqualTo(200);
        return this;
    }

    private Filter keepCookies() {
        return (request, response, context) -> {
            Response answer = context.next(request, response);
            for (Cookie cookie : answer.getDetailedCookies()) {
                if (cookie.getMaxAge() == 0 || cookie.getValue() == null || cookie.getValue().isEmpty()) {
                    cookies.remove(cookie.getName());
                } else {
                    cookies.put(cookie.getName(), cookie.getValue());
                }
            }
            return answer;
        };
    }

    private Filter holdToContract() {
        return (request, response, context) -> {
            Response answer = context.next(request, response);
            String path = URI.create(request.getURI()).getPath().substring(URI.create(baseUri).getPath().length());
            seen.add(contract.check(request.getMethod(), path, answer.statusCode(), answer.contentType(),
                    answer.asString()));
            return answer;
        };
    }
}
