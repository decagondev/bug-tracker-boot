package com.legacytonew.bugzooky.web.spa;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * The pages' addresses lead to the React app's screens (W9.S2, US-22). They handed over a route at a time
 * behind a property; since W9.S4 the pages are deleted and every one of their addresses is the app's, and
 * since W9.S5 (ADR-005) for good: a 301.
 */
class AppRoutesTest {

    @Test
    void eachOfThePagesAddressesHasTheAppsScreenForIt() {
        Map<String, String> sent = Map.ofEntries(Map.entry("/login", "/app/login"), Map.entry("/register", "/app/register"),
                Map.entry("/logout", "/app/login"),
                Map.entry("/bugs", "/app/bugs"), Map.entry("/bugs/new", "/app/bugs/new"), Map.entry("/bugs/form", "/app/bugs/new"),
                Map.entry("/bugs/3", "/app/bugs/3"), Map.entry("/bugs/abc", "/app/bugs/abc"), Map.entry("/bugs/bulk", "/app/bugs/bulk"),
                Map.entry("/admin/components", "/app/admin/components"), Map.entry("/admin/people", "/app/admin/people"));

        sent.forEach((page, screen) -> assertThat(AppRoutes.appScreenFor(page)).as(page).hasValue(screen));
    }

    @Test
    void otherAddressesAreNeverTheApps() {
        for (String other : Set.of("/api/v1/bugs", "/app/bugs", "/attachment/1/0", "/bugs/3/more", "/", "/bugzooky/bug.png",
                "/admin", "/admin/other", "/loginx")) {
            assertThat(AppRoutes.appScreenFor(other)).as(other).isEqualTo(Optional.empty());
        }
    }

    @Nested
    class InTheRunningApp extends BugzookyWebTest {

        @Test
        void aBrowserAskingForAPageIsSentToTheAppsScreenLoggedInOrNot() {
            Page list = web.get("/bugs?sort=priority");
            assertThat(list.status()).as("for good: the pages aren't coming back").isEqualTo(301);
            assertThat(list.location()).as("the pages' parameters are dropped").hasValue(web.resolve("/app/bugs").toString());
            assertThat(web.get("/bugs/3").location()).hasValue(web.resolve("/app/bugs/3").toString());
            assertThat(web.get("/login").location()).hasValue(web.resolve("/app/login").toString());

            loginAsScooby();
            assertThat(web.get("/bugs/form").location()).hasValue(web.resolve("/app/bugs/new").toString());
            assertThat(web.get("/admin/people").location()).hasValue(web.resolve("/app/admin/people").toString());
        }

        @Test
        void nothingAnswersAPostToAPagesAddressAnyMore() {
            loginAsScooby();
            Page posted = web.post("/bugs/form");

            assertThat(posted.status()).isEqualTo(404);
            assertThat(posted.location()).as("a post isn't sent to the app").isEmpty();
        }

        @Test
        void theEntryAddressLeadsToTheAppsLogin() {
            for (String entry : List.of("/", "/bugzooky", "/bugzooky/", "/bugzooky/index.jsp")) {
                Page answer = web.get(entry);

                assertThat(answer.status()).as(entry + ": where the app starts may change, so not for good").isEqualTo(302);
                assertThat(answer.location()).as(entry + ": in one step").hasValue(web.resolve("/app/login").toString());
            }
        }

        @Test
        void theApiAndTheAppAreUntouchedAndTheOriginalsAddressesGoStraightToTheApp() {
            assertThat(web.get("/app/bugs").status()).isEqualTo(200);
            assertThat(web.get("/api/v1/bugs").status()).isEqualTo(401);
            assertThat(web.get("/bugzooky/BugList.action").location()).hasValueSatisfying(l -> assertThat(l).endsWith("/examples/app/bugs"));
        }
    }
}
