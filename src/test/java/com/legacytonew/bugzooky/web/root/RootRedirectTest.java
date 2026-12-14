package com.legacytonew.bugzooky.web.root;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * An address outside the app's {@code /examples} goes to the same address inside it (asked for by the
 * maintainer after W6.S3): the server's root and a path left without the prefix no longer end at Tomcat's
 * bare 404.
 */
class RootRedirectTest extends BugzookyWebTest {

    private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    @LocalServerPort
    private int port;

    private HttpResponse<String> send(String method, String path) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void theRootGoesToTheApp() throws Exception {
        HttpResponse<String> root = send("GET", "/");

        assertThat(root.statusCode()).isEqualTo(302);
        assertThat(root.headers().firstValue("Location")).hasValue("/examples/");
    }

    @Test
    void aPathWithoutThePrefixGoesToTheSamePathInside() throws Exception {
        assertThat(send("GET", "/api-docs").headers().firstValue("Location")).hasValue("/examples/api-docs");
        assertThat(send("HEAD", "/api/v1/openapi.json?x=1").headers().firstValue("Location"))
                .hasValue("/examples/api/v1/openapi.json?x=1");
    }

    @Test
    void BUG054_anAddressTheServerRefusesIsRefusedNotSentOn() throws Exception {
        HttpResponse<String> refused = send("GET", "/examples/attachment/1/..%2F..%2Fauth%2Fme");

        assertThat(refused.statusCode()).as("an encoded slash: Tomcat's own 400").isEqualTo(400);
        assertThat(refused.headers().firstValue("Location")).as("no redirect to /examples/examples/…, again and again").isEmpty();
    }

    @Test
    void onlyReadsAreRedirected() throws Exception {
        assertThat(send("POST", "/login").statusCode()).isEqualTo(404);
    }

    @Test
    void theAppsOwnAddressesAreUntouched() throws Exception {
        assertThat(send("GET", "/examples/app/").statusCode()).isEqualTo(200);
        assertThat(send("GET", "/examples/no-such-page").statusCode()).isEqualTo(404);
    }

    @Test
    void anotherHostCannotBeNamedThroughThePath() throws Exception {
        HttpResponse<String> sneaky = send("GET", "//evil.example/x");

        assertThat(sneaky.headers().firstValue("Location")).hasValue("/examples/evil.example/x");
    }
}
