package com.legacytonew.bugzooky.web.spa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/**
 * W9.S2 (US-22): the pages hand over to the React app one route at a time. {@code bugzooky.ui.app-routes}
 * names the routes that have moved: a browser asking for one of their pages is sent to the app's screen
 * for it. Nothing has moved unless the property says so, and a route that hasn't keeps its page.
 */
class AppRoutesTest {

    @Test
    void eachRouteNamesItsPagesAndTheAppsScreenForThem() {
        AppRoutes all = AppRoutes.of("all");

        assertThat(all.moved()).containsExactlyInAnyOrder(AppRoutes.Route.values());
        Map<String, String> sent = Map.ofEntries(Map.entry("/login", "/app/login"), Map.entry("/register", "/app/register"),
                Map.entry("/bugs", "/app/bugs"), Map.entry("/bugs/new", "/app/bugs/new"), Map.entry("/bugs/form", "/app/bugs/new"),
                Map.entry("/bugs/3", "/app/bugs/3"), Map.entry("/bugs/abc", "/app/bugs/abc"), Map.entry("/bugs/bulk", "/app/bugs/bulk"),
                Map.entry("/admin/components", "/app/admin/components"), Map.entry("/admin/people", "/app/admin/people"));
        sent.forEach((page, screen) -> assertThat(all.appScreenFor(page)).as(page).hasValue(screen));
    }

    @Test
    void aRouteThatHasNotMovedKeepsItsPageAndOtherAddressesAreNeverTheApps() {
        AppRoutes some = AppRoutes.of(" bugs, bug ");

        assertThat(some.moved()).containsExactlyInAnyOrder(AppRoutes.Route.BUGS, AppRoutes.Route.BUG);
        assertThat(some.appScreenFor("/bugs")).hasValue("/app/bugs");
        assertThat(some.appScreenFor("/bugs/7")).hasValue("/app/bugs/7");
        assertThat(some.appScreenFor("/bugs/bulk")).as("the bulk page is its own route").isEmpty();
        assertThat(some.appScreenFor("/login")).isEmpty();
        for (String other : Set.of("/logout", "/api/v1/bugs", "/app/bugs", "/attachment/1/0", "/bugs/3/more", "/", "/bugzooky/bug.png")) {
            assertThat(AppRoutes.of("all").appScreenFor(other)).as(other).isEqualTo(Optional.empty());
        }
    }

    @Test
    void nothingHasMovedByDefaultAndAnUnknownRouteIsRefused() {
        assertThat(AppRoutes.of("").moved()).isEmpty();
        assertThat(AppRoutes.of("none").moved()).isEmpty();
        assertThatThrownBy(() -> AppRoutes.of("bugs,buggs")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("buggs").hasMessageContaining("login, register, bugs, bug, bulk, admin");
    }

    @Nested
    class ByDefault extends BugzookyWebTest {

        @Test
        void thePagesAnswerAsBefore() {
            assertThat(web.get("/login").status()).isEqualTo(200);
            assertThat(web.get("/bugs").location()).hasValueSatisfying(l -> assertThat(l).contains("/examples/login"));
        }
    }

    @Nested
    @TestPropertySource(properties = "bugzooky.ui.app-routes=bugs,bug")
    class WithTheListAndTheBugFormMoved extends BugzookyWebTest {

        @Test
        void aBrowserAskingForAMovedPageIsSentToTheAppsScreenLoggedInOrNot() {
            Page list = web.get("/bugs?sort=priority");
            assertThat(list.status()).isEqualTo(302);
            assertThat(list.location()).hasValue(web.resolve("/app/bugs").toString());
            assertThat(web.get("/bugs/3").location()).hasValueSatisfying(l -> assertThat(l).endsWith("/examples/app/bugs/3"));

            startNewSession();
            assertThat(web.get("/bugs/form").location()).hasValueSatisfying(l -> assertThat(l).endsWith("/examples/app/bugs/new"));
        }

        @Test
        void aRouteThatHasNotMovedKeepsItsPage() {
            assertThat(web.get("/login").status()).isEqualTo(200);
            loginAsScooby();
            Page bulk = web.get("/bugs/bulk");
            assertThat(bulk.status()).isEqualTo(200);
            assertThat(bulk.body()).contains("Bulk Add/Edit Bugs");
        }

        @Test
        void aFormStillPostedToAMovedPageIsStillTaken() {
            loginAsScooby();
            Page posted = web.post("/bugs/form");

            assertThat(posted.location().orElse("")).as("a post isn't sent to the app: " + posted.status()).doesNotContain("/app/");
        }
    }

    @Nested
    @TestPropertySource(properties = "bugzooky.ui.app-routes=all")
    class WithEveryRouteMoved extends BugzookyWebTest {

        @Test
        void theEntryAddressLeadsToTheAppsLogin() {
            Page entry = web.get("/");
            assertThat(entry.location()).hasValueSatisfying(l -> assertThat(l).endsWith("/examples/bugzooky/index.jsp"));
            assertThat(web.get("/bugzooky/index.jsp").location()).hasValue(web.resolve("/app/login").toString());
        }

        @Test
        void theApiTheAppAndTheOriginalsAddressesAreUntouched() {
            assertThat(web.get("/app/bugs").status()).isEqualTo(200);
            assertThat(web.get("/api/v1/bugs").status()).isEqualTo(401);
            assertThat(web.get("/bugzooky/BugList.action").location()).hasValueSatisfying(l -> assertThat(l).endsWith("/examples/bugs"));
        }
    }
}
