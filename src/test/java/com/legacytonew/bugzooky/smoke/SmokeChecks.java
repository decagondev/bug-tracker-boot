package com.legacytonew.bugzooky.smoke;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.parity.oracle.GoldenSeed;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import com.legacytonew.bugzooky.support.WebClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.Timeout;

/**
 * The ten smoke checks (quality-strategy §5): does the app start and does the critical path work,
 * including the negative paths a happy-path check would miss (BUG-008).
 *
 * <p>Written once, run two ways: {@link EmbeddedSmokeTest} against the app this build starts, and
 * {@link RemoteSmokeTest} against any running instance ({@code scripts/smoke.ps1} / {@code .sh}).
 * Checks only use what a browser can do, and assume the seed user {@code scooby} exists.
 *
 * <p>Writes: S7 edits a bug and restores it. S8 adds an attachment, which the legacy app can't
 * delete; it stays behind on a remote instance. Read-only mode ({@code smoke.readOnly=true}) skips
 * S7 and S8.
 */
@Tag("smoke")
@TestMethodOrder(MethodOrderer.DisplayName.class)
@Timeout(value = 10, unit = TimeUnit.SECONDS)
public abstract class SmokeChecks {

    private static final String LOGIN = "/bugzooky/Login.action";
    private static final String BUG_LIST = "/bugzooky/BugList.action";
    private static final byte[] ATTACHMENT = "smoke check attachment\n".getBytes(StandardCharsets.UTF_8);

    protected WebClient web;

    /** The context root under test, e.g. {@code http://localhost:8080/examples}. */
    protected abstract URI target();

    /** False skips the checks that change data (S7, S8). */
    protected abstract boolean writesAllowed();

    @BeforeEach
    void freshSession() {
        web = new WebClient(target());
    }

    @Test
    @DisplayName("S01 entry URL leads to the login page")
    void s01EntryUrlLeadsToLogin() {
        Page page = web.follow(web.get("/"));

        assertThat(page.status()).as(page.toString()).isEqualTo(200);
        assertThat(page.doc().select("input[name=username]")).as("username field").hasSize(1);
        assertThat(page.doc().select("input[name=password][type=password]")).as("password field").hasSize(1);
    }

    @Test
    @DisplayName("S02 protected page without a session redirects to login with targetUrl")
    void s02ProtectedPageRedirectsToLogin() {
        Page page = web.get("/bugzooky/SingleBug.action?bug=1");

        assertThat(page.status()).as(page.toString()).isEqualTo(302);
        assertThat(page.location()).hasValueSatisfying(location -> assertThat(location)
                .contains(LOGIN)
                .contains("targetUrl=%2Fbugzooky%2FSingleBug.action%3Fbug%3D1"));
    }

    @Test
    @DisplayName("S03 wrong password is refused and gives no session")
    void s03WrongPasswordIsRefused() {
        Page page = loginAs("scooby", "not-the-password");

        assertThat(page.status()).as("back on the login page " + page).isEqualTo(200);
        assertThat(page.formFor("Login.action").value("username")).isEqualTo("scooby");
        assertThat(web.get(BUG_LIST).status()).as("still not logged in").isEqualTo(302);
        // BUG-008 (legacy defect, kept until DEV-001 in W1.S14): the reason is never shown. When the
        // fix lands this assertion flips to expect the "does not match" message.
        assertThat(page.body()).doesNotContain("does not match");
    }

    @Test
    @DisplayName("S04 valid login reaches the bug list with the seed bugs")
    void s04LoginShowsBugList() {
        loginAsScooby();
        Page list = web.get(BUG_LIST);

        assertThat(list.status()).as(list.toString()).isEqualTo(200);
        List<String> ids = BugzookyWebTest.bugListRows(list).stream().map(row -> row.get(0)).collect(Collectors.toList());
        assertThat(ids).as("bug ids").containsAll(seedIds());
    }

    @Test
    @DisplayName("S05 edit form renders with component, owner and priority options")
    void s05EditFormHasOptions() {
        loginAsScooby();
        Page form = web.get("/bugzooky/SingleBug.action?bug=1");

        assertThat(form.status()).as(form.toString()).isEqualTo(200);
        GoldenSeed seed = GoldenSeed.load();
        assertThat(options(form, "bug.component"))
                .containsAll(seed.components().stream().map(GoldenSeed.Component::name).collect(Collectors.toList()));
        assertThat(options(form, "bug.owner"))
                .containsAll(seed.people().stream().map(GoldenSeed.Person::username).collect(Collectors.toList()));
        assertThat(options(form, "bug.priority"))
                .containsExactly("Blocker", "Critical", "High", "Medium", "Low", "Trivial");
        assertThat(form.formFor("SingleBug.action").value("bug.shortDescription")).isNotBlank();
    }

    @Test
    @DisplayName("S06 save with a missing required field shows the field error")
    void s06MissingFieldShowsError() {
        loginAsScooby();
        Page page = editForm(1).set("bug.shortDescription", "").submit("save");

        assertThat(page.status()).as("form re-displayed " + page).isEqualTo(200);
        assertThat(page.doc().select(".error, .errorHeader, ol li").text())
                .as("error list").containsIgnoringCase("short description");
    }

    @Test
    @DisplayName("S07 valid edit saves, shows on the list, and is restored")
    void s07EditSavesAndIsRestored() {
        assumeTrue(writesAllowed(), "read-only smoke run");
        loginAsScooby();
        String original = editForm(1).value("bug.shortDescription");
        String marker = "Smoke check edit " + System.nanoTime();
        try {
            Page saved = editForm(1).set("bug.shortDescription", marker).submit("save");
            assertThat(saved.status()).as(saved.toString()).isEqualTo(302);
            assertThat(saved.location()).hasValueSatisfying(l -> assertThat(l).contains(BUG_LIST));
            assertThat(descriptionOf(web.follow(saved), "1")).isEqualTo(marker);
        } finally {
            Page restored = editForm(1).set("bug.shortDescription", original).submit("save");
            assertThat(restored.status()).as("restore " + restored).isEqualTo(302);
        }
        assertThat(editForm(1).value("bug.shortDescription")).as("restored").isEqualTo(original);
    }

    @Test
    @DisplayName("S08 attachment upload and download round-trip byte for byte")
    void s08AttachmentRoundTrip() {
        assumeTrue(writesAllowed(), "read-only smoke run");
        loginAsScooby();
        int index = web.get("/bugzooky/SingleBug.action?bug=0").doc().select("a[href*=/attachment/0/]").size();

        Page saved = editForm(0).file("newAttachment", "smoke.txt", "text/plain", ATTACHMENT).submit("save");
        assertThat(saved.status()).as(saved.toString()).isEqualTo(302);

        Page download = web.get("/attachment/0/" + index);
        assertThat(download.status()).as(download.toString()).isEqualTo(200);
        assertThat(download.bytes()).isEqualTo(ATTACHMENT);
    }

    @Test
    @DisplayName("S09 admin page renders the people and components forms")
    void s09AdminPageRendersBothForms() {
        loginAsScooby();
        Page admin = web.get("/bugzooky/AdministerPeople.action");

        assertThat(admin.status()).as(admin.toString()).isEqualTo(200);
        assertThat(admin.doc().select("input[name^=people][name$=.username]").eachAttr("value"))
                .as("people").contains("scooby");
        assertThat(admin.doc().select("input[name^=components][name$=.name]")).as("components").isNotEmpty();
    }

    @Test
    @DisplayName("S10 logout ends the session")
    void s10LogoutEndsSession() {
        loginAsScooby();
        assertThat(web.get(BUG_LIST).status()).as("logged in").isEqualTo(200);

        Page exit = web.get("/bugzooky/Logout.action");
        assertThat(exit.status()).as(exit.toString()).isEqualTo(200);
        assertThat(exit.body()).contains("Thank you for taking the time");
        assertThat(web.get(BUG_LIST).status()).as("logged out").isEqualTo(302);
    }

    private Page loginAs(String username, String password) {
        return web.get(LOGIN).formFor("Login.action").set("username", username).set("password", password).submit("login");
    }

    private void loginAsScooby() {
        Page result = loginAs("scooby", "scooby");
        assertThat(result.status()).as("login " + result).isEqualTo(302);
    }

    private StripesForm editForm(int bug) {
        return web.get("/bugzooky/SingleBug.action?bug=" + bug).formFor("SingleBug.action");
    }

    private static List<String> options(Page page, String select) {
        return page.doc().select("select[name=" + select + "] option").eachText();
    }

    private static String descriptionOf(Page list, String id) {
        return BugzookyWebTest.bugListRows(list).stream().filter(row -> row.get(0).equals(id))
                .map(row -> row.get(2)).findFirst().orElseThrow(() -> new AssertionError("no bug " + id + " on " + list));
    }

    private static List<String> seedIds() {
        return GoldenSeed.load().bugs().stream().map(b -> String.valueOf(b.id())).collect(Collectors.toList());
    }

}
