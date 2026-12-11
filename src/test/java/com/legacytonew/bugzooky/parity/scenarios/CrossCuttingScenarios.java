package com.legacytonew.bugzooky.parity.scenarios;

import static com.legacytonew.bugzooky.parity.scenario.Expectations.landedOn;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.listRow;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.message;
import static com.legacytonew.bugzooky.parity.scenario.Givens.goldenSeed;
import static com.legacytonew.bugzooky.parity.scenario.Givens.loggedInAs;
import static com.legacytonew.bugzooky.parity.scenario.Scenario.scenario;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.parity.driver.BugForm;
import com.legacytonew.bugzooky.parity.driver.HtmlDetailsDriver;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.parity.oracle.AttachmentFixture;
import com.legacytonew.bugzooky.parity.scenario.Expectation;
import com.legacytonew.bugzooky.parity.scenario.Scenario;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalog;

/**
 * Cross-cutting behaviours, BHV-044…BHV-049 (W1.S10). BHV-043 (how errors are named) is covered by
 * the field-error scenarios in the other catalogues; BHV-047 (plain-text passwords) can't be seen
 * through the pages.
 */
public final class CrossCuttingScenarios implements ScenarioCatalog {

    /** Without the dead "<< Back To Examples Index" link (DEV-017, BUG-005). */
    private static final List<String> NAVIGATION = List.of("Bug List", "Add Bug", "Bulk Add", "Administer");

    private static final Map<Screen, String> PATHS = new LinkedHashMap<>();

    static {
        PATHS.put(Screen.LOGIN, "/examples/bugzooky/Login.action");
        PATHS.put(Screen.REGISTER, "/examples/bugzooky/Register.action");
        PATHS.put(Screen.BUG_LIST, "/examples/bugzooky/BugList.action");
        PATHS.put(Screen.BUG_FORM, "/examples/bugzooky/SingleBug.action");
        PATHS.put(Screen.BULK_FORM, "/examples/bugzooky/MultiBug.action");
        PATHS.put(Screen.ADMIN, "/examples/bugzooky/AdministerComponents.action");
    }

    @Override
    public List<Scenario<?>> scenarios() {
        return List.of(
                // DEV-017 (W3.S1): the original also linked to an examples index that was never ported (BUG-005).
                scenario("BHV-044", "Every screen shares the same navigation")
                        .implementsDeviation("DEV-017")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> List.of(Screen.BUG_LIST, Screen.BUG_FORM, Screen.BULK_FORM, Screen.ADMIN).stream()
                                .collect(Collectors.toMap(s -> s, s -> c.layout().navigation(s), (a, b) -> a, LinkedHashMap::new)))
                        .then(new Expectation<Map<Screen, List<String>>>("navigation " + NAVIGATION + " on each", (nav, c) ->
                                nav.forEach((screen, links) -> assertThat(links).as(screen.name()).isEqualTo(NAVIGATION)))),

                // The bug list until W3.S4, the bug form until W3.S5, the bulk page until W3.S8, the admin page until
                // W3.S10, the login page until W3.S11; the registration page, still a JSP, since.
                scenario("BHV-045", "The footer offers the page's own JSP and every source file")
                        .given(goldenSeed())
                        .when(c -> c.html().footer(Screen.REGISTER))
                        .then(new Expectation<HtmlDetailsDriver.Footer>("Register.jsp, plus the golden class list", (f, c) -> {
                            assertThat(f.viewThisPage()).hasValue("/bugzooky/Register.jsp");
                            assertThat(f.sourceFiles().stream().filter(s -> s.startsWith("/WEB-INF/src/"))
                                    .map(s -> s.substring("/WEB-INF/src/".length())).collect(Collectors.toList()))
                                    .containsExactlyElementsOf(goldenSourceFiles());
                        })),

                // DEV-021 (W3.S4): the original linked the list to BugList.jsp, which a Spring page replaced.
                scenario("BHV-045", "A page moved to Spring has no JSP to show")
                        .implementsDeviation("DEV-021")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().footer(Screen.BUG_LIST))
                        .then(new Expectation<HtmlDetailsDriver.Footer>("no \"View this JSP\"; BugList.jsp not listed", (f, c) -> {
                            assertThat(f.viewThisPage()).isEmpty();
                            assertThat(f.sourceFiles()).doesNotContain("/bugzooky/BugList.jsp").contains("/bugzooky/Register.jsp");
                        })),

                // DEV-021 (W3.S11): the original linked the login page to Login.jsp, and the exit page to Exit.jsp.
                scenario("BHV-045", "The login and exit pages, moved to Spring, have no JSP to show")
                        .implementsDeviation("DEV-021")
                        .given(goldenSeed())
                        .when(c -> List.of(c.html().footer(Screen.LOGIN), c.html().footer(Screen.EXIT)))
                        .then(new Expectation<List<HtmlDetailsDriver.Footer>>("no \"View this JSP\"; Login.jsp and Exit.jsp not listed", (fs, c) ->
                                fs.forEach(f -> {
                                    assertThat(f.viewThisPage()).isEmpty();
                                    assertThat(f.sourceFiles()).doesNotContain("/bugzooky/Login.jsp", "/bugzooky/Exit.jsp");
                                }))),

                // DEV-021 (W3.S10): the original linked the admin page to AdministerBugzooky.jsp.
                scenario("BHV-045", "The admin page, moved to Spring, has no JSP to show")
                        .implementsDeviation("DEV-021")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().footer(Screen.ADMIN))
                        .then(new Expectation<HtmlDetailsDriver.Footer>("no \"View this JSP\"; AdministerBugzooky.jsp not listed", (f, c) -> {
                            assertThat(f.viewThisPage()).isEmpty();
                            assertThat(f.sourceFiles()).doesNotContain("/bugzooky/AdministerBugzooky.jsp");
                        })),

                // DEV-021 (W3.S5): the original linked the bug form to AddEditBug.jsp.
                scenario("BHV-045", "The bug form, moved to Spring, has no JSP to show")
                        .implementsDeviation("DEV-021")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().footer(Screen.BUG_FORM))
                        .then(new Expectation<HtmlDetailsDriver.Footer>("no \"View this JSP\"; AddEditBug.jsp not listed", (f, c) -> {
                            assertThat(f.viewThisPage()).isEmpty();
                            assertThat(f.sourceFiles()).doesNotContain("/bugzooky/AddEditBug.jsp", "/bugzooky/BugList.jsp");
                        })),

                // DEV-021 (W3.S8): the original linked the bulk page to BulkAddEditBugs.jsp.
                scenario("BHV-045", "The bulk page, moved to Spring, has no JSP to show")
                        .implementsDeviation("DEV-021")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().footer(Screen.BULK_FORM))
                        .then(new Expectation<HtmlDetailsDriver.Footer>("no \"View this JSP\"; BulkAddEditBugs.jsp not listed", (f, c) -> {
                            assertThat(f.viewThisPage()).isEmpty();
                            assertThat(f.sourceFiles()).doesNotContain("/bugzooky/BulkAddEditBugs.jsp", "/bugzooky/AddEditBug.jsp");
                        })),

                scenario("BHV-045", "The source viewer shows a class's source")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            assertThat(c.html().openSource("/WEB-INF/src/Bug.java").screen()).as("screen").isEqualTo(Screen.SOURCE);
                            return c.html().sourceShown();
                        })
                        .then(new Expectation<String>("Bug.java's text", (text, c) -> assertThat(text)
                                .startsWith("package net.sourceforge.stripes.examples.bugzooky.biz;").contains("public class Bug"))),

                scenario("BHV-045", "The source viewer refuses WEB-INF outside src")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().openSource("/WEB-INF/web.xml"))
                        .then(landedOn(Screen.ERROR))
                        .and(message("Naughty, naughty. We mustnt hack the URL now.")),

                scenario("BHV-045", "The source viewer fails on a missing file")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().openSource("/bugzooky/Nope.jsp"))
                        .then(landedOn(Screen.ERROR)),

                scenario("BHV-045", "The source viewer needs a login")
                        .alsoCovers("BHV-001")
                        .given(goldenSeed())
                        .when(c -> c.html().openSource("/bugzooky/taglibs.jsp"))
                        .then(landedOn(Screen.LOGIN)),

                // DEV-022 (W3.S4): the original showed every user's email address here, with no login (BUG-033).
                scenario("BHV-053", "A JSP asked for directly is not found")
                        .implementsDeviation("DEV-022")
                        .given(goldenSeed())
                        .when(c -> c.html().openAddress("/bugzooky/AdministerBugzooky.jsp"))
                        .then(landedOn(Screen.NOT_FOUND)),

                scenario("BHV-046", "Changes are lost when the app restarts")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.bugs().save(BugForm.edit(1).shortDescription("Before the restart"));
                            c.restart();
                            c.identity().login("scooby", "scooby");
                            return c.bugs().list();
                        })
                        .then(listRow(1, "is back to the seed", r ->
                                assertThat(r.shortDescription()).isEqualTo("Another bug!  Oh no!."))),

                scenario("BHV-048", "Pages live at /examples/bugzooky/*.action")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> PATHS.keySet().stream()
                                .collect(Collectors.toMap(s -> s, s -> c.html().pathOf(s), (a, b) -> a, LinkedHashMap::new)))
                        .then(new Expectation<Map<Screen, String>>("paths " + PATHS, (paths, c) ->
                                assertThat(paths).containsExactlyEntriesOf(PATHS))),

                scenario("BHV-048", "Attachments are linked at /examples/attachment/{bug}/{index}")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            for (AttachmentFixture f : List.of(AttachmentFixture.HELLO_TEXT, AttachmentFixture.PNG_IMAGE)) {
                                c.attachments().attach(1, f.fileName(), f.contentType(), f.bytes());
                            }
                            return c.html().attachmentLinks(1);
                        })
                        .then(new Expectation<List<String>>("two links", (links, c) ->
                                assertThat(links).containsExactly("/examples/attachment/1/0", "/examples/attachment/1/1"))),

                dateFor("en-US"),
                dateFor("en-GB"),
                dateFor("fr-FR"),
                scenario("BHV-049", "Without Accept-Language the list prints Date.toString()")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().bugListDate(Optional.empty()))
                        .then(new Expectation<HtmlDetailsDriver.DateShown>("like \"Thu Dec 10 04:05:04 GMT 2026\"", (d, c) ->
                                assertThat(d.text()).matches("[A-Z][a-z]{2} [A-Z][a-z]{2} \\d{2} \\d{2}:\\d{2}:\\d{2} \\S+ \\d{4}"))));
    }

    /** BHV-049: whatever the browser asks for, the en-GB server prints its own medium date. */
    private static Scenario<?> dateFor(String acceptLanguage) {
        return scenario("BHV-049", "With Accept-Language " + acceptLanguage + " the list prints the server's en-GB date")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> c.html().bugListDate(Optional.of(acceptLanguage)))
                .then(new Expectation<HtmlDetailsDriver.DateShown>("today as \"d MMM yyyy\", Content-Language en-GB", (d, c) -> {
                    assertThat(d.text()).isEqualTo(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                            .withLocale(Locale.UK).format(LocalDate.now()));
                    assertThat(d.contentLanguage()).hasValue("en-GB");
                }));
    }

    private static List<String> goldenSourceFiles() {
        try (InputStream in = CrossCuttingScenarios.class.getResourceAsStream("/golden/source-viewer-files.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().map(String::strip)
                    .filter(l -> !l.isEmpty() && !l.startsWith("#")).collect(Collectors.toList());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
