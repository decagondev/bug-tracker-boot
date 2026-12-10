package com.legacytonew.bugzooky.parity.oracle;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.WebClient;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * BHV-049 / BUG-019 (legacy behaviour, preserved): the pages format dates in the <em>server's</em>
 * default locale whenever the request sends any Accept-Language; what the header asks for is
 * ignored. The tests run with the JVM pinned to en-GB (pom.xml), like the baseline was characterized.
 */
class DateFormatCharacterizationTest extends BugzookyWebTest {

    @ParameterizedTest
    @ValueSource(strings = {"en-US", "en-GB", "fr-FR", "ja"})
    void datesFollowTheServerLocaleNotTheBrowser(String acceptLanguage) {
        WebClient client = new WebClient(URI.create(web.resolve("/").toString().replaceAll("/$", "")))
                .acceptLanguage(acceptLanguage);
        client.get("/bugzooky/Login.action").formFor("Login.action").set("username", "scooby").set("password", "scooby")
                .submit("login");

        Page list = client.get("/bugzooky/BugList.action");

        String today = LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.UK));
        assertThat(Locale.getDefault()).as("test JVM locale (pom.xml argLine)").isEqualTo(Locale.UK);
        assertThat(list.header("Content-Language")).hasValue("en-GB");
        assertThat(bugListRows(list)).extracting(row -> row.get(1)).containsOnly(today);
    }
}
