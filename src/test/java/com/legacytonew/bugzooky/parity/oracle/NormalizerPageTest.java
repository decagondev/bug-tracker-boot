package com.legacytonew.bugzooky.parity.oracle;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.WebClient;
import org.junit.jupiter.api.Test;

/**
 * The normalizer against real pages: what differs between sessions and between locales must disappear,
 * and nothing else. This is the property the differential harness (W1.S11) relies on.
 */
class NormalizerPageTest extends BugzookyWebTest {

    private final Normalizer normalizer = Normalizer.standard();

    @Test
    void twoSessionsSeeTheSameNormalizedPages() {
        for (String path : new String[] {"/bugzooky/BugList.action", "/bugzooky/SingleBug.action?bug=1",
                "/bugzooky/AdministerPeople.action", "/bugzooky/BulkAddEditBugs.jsp"}) {
            String first = normalizer.normalize(loggedIn("en-US").get(path).body());
            String second = normalizer.normalize(loggedIn("en-US").get(path).body());

            assertThat(second).as(path).isEqualTo(first);
            assertThat(first).as(path + " still has real content").contains("scooby");
        }
    }

    @Test
    void theBugListNormalizesTheSameInEveryDateFormat() {
        // en-US "Dec 10, 2026", en-GB "10 Dec 2026", no header: Date.toString() (BHV-049).
        String us = normalizer.normalize(loggedIn("en-US").get("/bugzooky/BugList.action").body());
        String gb = normalizer.normalize(loggedIn("en-GB").get("/bugzooky/BugList.action").body());
        String none = normalizer.normalize(loggedIn(null).get("/bugzooky/BugList.action").body());

        assertThat(gb).isEqualTo(us);
        assertThat(none).isEqualTo(us);
        assertThat(us).contains("<td><DATE></td>");
    }

    @Test
    void realDifferencesSurvive() {
        WebClient a = loggedIn("en-US");
        String before = normalizer.normalize(a.get("/bugzooky/BugList.action").body());
        a.get("/bugzooky/SingleBug.action?bug=2").formFor("SingleBug.action")
                .set("bug.shortDescription", "Changed").submit("save");
        String after = normalizer.normalize(a.get("/bugzooky/BugList.action").body());

        assertThat(after).isNotEqualTo(before).contains("Changed");
    }

    /** A fresh client (own session) logged in as scooby, sending the given Accept-Language. */
    private WebClient loggedIn(String acceptLanguage) {
        WebClient client = new WebClient(URI.create(web.resolve("/").toString().replaceAll("/$", "")))
                .acceptLanguage(acceptLanguage);
        int status = client.get("/bugzooky/Login.action").formFor("Login.action")
                .set("username", "scooby").set("password", "scooby").submit("login").status();
        assertThat(status).isEqualTo(302);
        return client;
    }
}
