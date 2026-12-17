package com.legacytonew.bugzooky.parity.scenarios;

import static com.legacytonew.bugzooky.parity.scenario.Expectations.landedOn;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.listRow;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.message;
import static com.legacytonew.bugzooky.parity.scenario.Givens.goldenSeed;
import static com.legacytonew.bugzooky.parity.scenario.Givens.loggedInAs;
import static com.legacytonew.bugzooky.parity.scenario.Scenario.scenario;
import static org.assertj.core.api.Assertions.assertThat;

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
import com.legacytonew.bugzooky.parity.driver.LayoutDriver;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.parity.oracle.AttachmentFixture;
import com.legacytonew.bugzooky.parity.scenario.Expectation;
import com.legacytonew.bugzooky.parity.scenario.Scenario;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalog;

/**
 * Cross-cutting behaviours, BHV-044…BHV-049 (W1.S10) and BHV-056 (W4.S4). BHV-043 (how errors are named) is covered by
 * the field-error scenarios in the other catalogues; BHV-047 (plain-text passwords) can't be seen
 * through the pages.
 */
public final class CrossCuttingScenarios implements ScenarioCatalog {

    /** The layout's files and the type each is served as (BHV-056; the script's since W4.S3, DEV-033). */
    private static final Map<String, String> STATIC_TYPES = Map.of("bugzooky.css", "text/css", "bugzooky.js",
            "text/javascript", "bug.png", "image/png", "trash.png", "image/png");

    /**
     * As shipped: the bytes of the original's copy kept among the test resources, under
     * {@code original/bugzooky/} (the app's own copies left with the pages in W9.S4; BUG-057), and its type. The
     * text files are compared up to their line endings, which are the checkout's: a Windows worktree of
     * {@code baseline/wave-0} has CRLF, the repository LF ({@code LayoutFilesTest} pins the bytes).
     */
    private static void isServedAsShipped(String name, com.legacytonew.bugzooky.parity.driver.Download file) {
        try (java.io.InputStream shipped = CrossCuttingScenarios.class.getResourceAsStream("/original/bugzooky/" + name)) {
            assertThat(shipped).as("original/bugzooky/%s among the test resources", name).isNotNull();
            assertThat(file.status()).as(name).isEqualTo(200);
            byte[] expected = shipped.readAllBytes();
            if (name.endsWith(".png")) {
                assertThat(file.bytes()).as(name).isEqualTo(expected);
            } else {
                assertThat(lf(file.bytes())).as(name).isEqualTo(lf(expected));
            }
            assertThat(file.contentType()).as(name).isEqualTo(STATIC_TYPES.get(name));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static String lf(byte[] text) {
        return new String(text, java.nio.charset.StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    /** Without the dead "<< Back To Examples Index" link (DEV-017, BUG-005). */
    private static final List<String> NAVIGATION = List.of("Bugs", "Bulk add", "Administer");

    /** What the source viewer showed, refused and failed on (DEV-003). */
    private static final List<String> VIEWER_PATHS = List.of("/WEB-INF/src/Bug.java", "/WEB-INF/src/RegisterActionBean.java",
            "/bugzooky/taglibs.jsp", "/bugzooky/Register.jsp", "/WEB-INF/web.xml", "/bugzooky/Nope.jsp");

    private static final Map<Screen, String> PATHS = new LinkedHashMap<>();

    static {
        // DEV-011 (W4.S6): the original's were /examples/bugzooky/Login.action, Register.action,
        // BugList.action, SingleBug.action, MultiBug.action and AdministerComponents.action.
        PATHS.put(Screen.LOGIN, "/examples/login");
        PATHS.put(Screen.REGISTER, "/examples/register");
        PATHS.put(Screen.BUG_LIST, "/examples/bugs");
        PATHS.put(Screen.BUG_FORM, "/examples/bugs/new");
        PATHS.put(Screen.BULK_FORM, "/examples/bugs/bulk");
        PATHS.put(Screen.ADMIN, "/examples/admin/components");
    }

    @Override
    public List<Scenario<?>> scenarios() {
        return List.of(
                // DEV-017 (W3.S1): the original also linked to an examples index that was never ported (BUG-005).
                scenario("BHV-044", "No screen's navigation leads to an examples index")
                        .implementsDeviation("DEV-017")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> List.of(Screen.BUG_LIST, Screen.BUG_FORM, Screen.BULK_FORM, Screen.ADMIN).stream()
                                .collect(Collectors.toMap(s -> s, s -> c.layout().navigation(s), (a, b) -> a, LinkedHashMap::new)))
                        .then(new Expectation<Map<Screen, List<String>>>("a menu, with no entry about examples, on each", (nav, c) ->
                                nav.forEach((screen, links) -> assertThat(links).as(screen.name()).isNotEmpty()
                                        .noneMatch(link -> link.toLowerCase(Locale.ROOT).contains("example"))))),

                // DEV-043 (W11.S2, ADR-020): Daylight's menu. "Add Bug" left it for a "New bug" link on the bug list.
                scenario("BHV-044", "Every screen shares the same navigation")
                        .implementsDeviation("DEV-043")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> List.of(Screen.BUG_LIST, Screen.BUG_FORM, Screen.BULK_FORM, Screen.ADMIN).stream()
                                .collect(Collectors.toMap(s -> s, s -> c.layout().navigation(s), (a, b) -> a, LinkedHashMap::new)))
                        .then(new Expectation<Map<Screen, List<String>>>("navigation " + NAVIGATION + " on each", (nav, c) ->
                                nav.forEach((screen, links) -> assertThat(links).as(screen.name()).isEqualTo(NAVIGATION)))),

                // DEV-045 (W12.S2): the bug list as a board. The same bugs as the list, by status, in the list's order.
                scenario("BHV-017", "The bug list can be shown as a board of columns by status")
                        .implementsDeviation("DEV-045")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.layout().board())
                        .then(new Expectation<Map<String, List<Integer>>>("a column for each status, holding the list's bugs in its order", (board, c) -> {
                            assertThat(board.keySet()).containsExactly("New", "Assigned", "Resolved", "Closed");
                            List<Integer> all = board.values().stream().flatMap(List::stream).toList();
                            assertThat(all).hasSize(5).doesNotHaveDuplicates();
                            board.values().forEach(ids -> assertThat(ids).isSorted());
                        })),

                // DEV-047 (W18.S1): "Assigned to me". In the golden seed scooby owns one bug, #3.
                scenario("BHV-017", "\"Assigned to me\" shows only the signed-in person's bugs")
                        .implementsDeviation("DEV-047")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.layout().assignedToMe())
                        .then(new Expectation<LayoutDriver.Mine>("bug #3 alone, the toggle pressed", (mine, c) -> {
                            assertThat(mine.ids()).containsExactly(3);
                            assertThat(mine.pressed()).isTrue();
                        })),

                // DEV-049 (W20.S1): the list filtered by who filed a bug; the seeded bugs name no reporter.
                scenario("BHV-017", "The list shows the bugs the signed-in person filed, and only those")
                        .implementsDeviation("DEV-049")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().fileThenListReportedByMe("Filed by Scooby for the filter"))
                        .then(new Expectation<List<String>>("only the bug scooby filed", (listed, c) ->
                                assertThat(listed).containsExactly("Filed by Scooby for the filter"))),

                // DEV-049 (W20.S3): a comment's author changes it, and it says it was edited.
                scenario("BHV-026", "The person who wrote a comment changes it, and it says it was edited")
                        .implementsDeviation("DEV-049")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().commentThenEdit(2, "It fails on Tuesdays.", "It fails on Mondays."))
                        .then(new Expectation<List<String>>("the changed text, marked edited", (listed, c) ->
                                assertThat(listed).containsExactly("It fails on Mondays. (edited)"))),

                // DEV-049 (W20.S4): the list as a CSV file, with the list's filters and sort.
                scenario("BHV-017", "The list downloads as a CSV file with its filters and sort")
                        .implementsDeviation("DEV-049")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().exportCsv("status=New&sort=priority"))
                        .then(new Expectation<List<String>>("the header, then the new bugs by priority", (lines, c) ->
                                assertThat(lines).containsExactly(
                                        "ID,Short description,Status,Priority,Component,Owner,Opened,Changed,"
                                                + "Due date,Percent complete",
                                        "4,Development team gone missing.,New,Blocker,Component 2,fred,<opened>,"
                                                + "<changed>,,",
                                        "3,Oh good lord - I found a fourth bug.,New,Critical,Component 3,scooby,"
                                                + "<opened>,<changed>,,",
                                        "2,Three bugs?  This is just getting out of hand.,New,High,Component 0,"
                                                + "shaggy,<opened>,<changed>,,"))),

                // DEV-049 (W21.S1, ADR-023): labels, one list of names whatever their case, and the list by them.
                scenario("BHV-017", "Bugs are labelled with free text, one list of names, and listed by label")
                        .implementsDeviation("DEV-049")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().labelThenList("label=ui&label=nobody"))
                        .then(new Expectation<List<String>>("each name once, spelt as first used", (seen, c) ->
                                assertThat(seen).containsExactly("[\"Login\",\"ui\"]", "[\"Crash\",\"ui\"]",
                                        "2,4", "Crash=1", "Login=1", "ui=2"))),

                // DEV-049 (W21.S3): tidying labels, a merge, a rename and a delete, each in the bugs' history.
                scenario("BHV-017", "Labels are merged, renamed and deleted, and each bug's history says so")
                        .implementsDeviation("DEV-049")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().tidyLabels())
                        .then(new Expectation<List<String>>("the merge, the rename and the delete", (seen, c) ->
                                assertThat(seen).containsExactly("merged into Interface=2", "Interface=2",
                                        "UI kit=2", "", "none -> ui", "ui -> Interface", "Interface -> UI kit",
                                        "UI kit -> none"))),

                // DEV-049 (W21.S4, ADR-023): links between bugs; a duplicate is closed.
                scenario("BHV-017", "Bugs are linked as duplicates and blockers, and a duplicate is closed")
                        .implementsDeviation("DEV-049")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().linkThenUnlink())
                        .then(new Expectation<List<String>>("each side's links, the duplicate closed", (seen, c) ->
                                assertThat(seen).containsExactly("duplicatedBy #3 Closed, blockedBy #1 Assigned",
                                        "bug 3 Closed", "duplicatedBy #3 Closed",
                                        "link: Blocked by #1 -> none"))),

                // DEV-049 (W22.S1, ADR-024): who watches a bug.
                scenario("BHV-017", "The owner and commenters watch a bug, and stopping holds until watching again")
                        .implementsDeviation("DEV-049")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().watchThenStop())
                        .then(new Expectation<List<String>>("who watches, each time", (seen, c) ->
                                assertThat(seen).containsExactly("false shaggy", "true scooby,shaggy", "false shaggy",
                                        "true scooby,shaggy"))),

                // DEV-049 (W22.S2, ADR-024): notifications of what is done to a watched bug.
                scenario("BHV-017", "A change or a comment notifies the bug's watchers but whoever made it")
                        .implementsDeviation("DEV-049")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().notifyThenRead())
                        .then(new Expectation<List<String>>("each time, how many are unread and each one", (seen, c) ->
                                assertThat(seen).containsExactly("0: ",
                                        "2: change #2 by scooby, comment #2 by scooby",
                                        "1: change #2 by scooby read, comment #2 by scooby",
                                        "0: change #2 by scooby read, comment #2 by scooby read"))),

                // DEV-049 (W22.S3, ADR-024): an @username in a comment, or added by its edit.
                scenario("BHV-017", "A mention notifies that person, and an edit notifies those it newly mentions")
                        .implementsDeviation("DEV-049")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().mentionThenEdit())
                        .then(new Expectation<List<String>>("each person's notifications", (seen, c) ->
                                assertThat(seen).containsExactly("velma: mention #3 by scooby",
                                        "daphne: mention #3 by scooby", "shaggy: "))),

                // DEV-044 (W11.S5 on, ADR-020): Daylight's words for the screens. Grows as each screen is rebuilt.
                scenario("BHV-044", "The screens are titled in Daylight's words")
                        .implementsDeviation("DEV-044")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> List.of(Screen.BUG_LIST, Screen.BUG_FORM, Screen.BULK_FORM, Screen.ADMIN, Screen.LOGIN, Screen.REGISTER).stream()
                                .collect(Collectors.toMap(s -> s, s -> c.layout().title(s), (a, b) -> a, LinkedHashMap::new)))
                        .then(new Expectation<Map<Screen, String>>("\"Bugs\", \"New bug\", \"Bulk add\", \"Administer\", \"Sign in\" and \"Create an account\"", (titles, c) ->
                                assertThat(titles).containsExactly(Map.entry(Screen.BUG_LIST, "Bugs"),
                                        Map.entry(Screen.BUG_FORM, "New bug"), Map.entry(Screen.BULK_FORM, "Bulk add"),
                                        Map.entry(Screen.ADMIN, "Administer"), Map.entry(Screen.LOGIN, "Sign in"),
                                        Map.entry(Screen.REGISTER, "Create an account")))),

                // DEV-003 (W3.S12): every legacy page's footer offered "View this JSP" and a menu of the JSPs and
                // the Java sources, opening the source viewer (the menu had to list exactly the original's classes,
                // BUG-018). The footer keeps only "Built on Stripes".
                scenario("BHV-045", "No screen offers the source viewer")
                        .implementsDeviation("DEV-003")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> List.of(Screen.BUG_LIST, Screen.BUG_FORM, Screen.BULK_FORM, Screen.ADMIN, Screen.REGISTER,
                                Screen.LOGIN, Screen.EXIT).stream().map(s -> c.html().footer(s)).collect(Collectors.toList()))
                        .then(new Expectation<List<HtmlDetailsDriver.Footer>>("no \"View this JSP\" and no source files, on each", (fs, c) ->
                                fs.forEach(f -> {
                                    assertThat(f.viewThisPage()).isEmpty();
                                    assertThat(f.sourceFiles()).isEmpty();
                                }))),

                // DEV-003 (W3.S12): the viewer showed a class's or a JSP's text, refused WEB-INF outside WEB-INF/src
                // on Stripes' error page, and failed on a missing file (RISK-003).
                scenario("BHV-045", "The source viewer's addresses are not found")
                        .implementsDeviation("DEV-003")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> VIEWER_PATHS.stream().map(p -> c.html().openSource(p).screen()).collect(Collectors.toList()))
                        .then(new Expectation<List<Screen>>("NOT_FOUND for each", (screens, c) ->
                                assertThat(screens).containsOnly(Screen.NOT_FOUND).hasSize(VIEWER_PATHS.size()))),

                // DEV-003 (W3.S12): the viewer needed a login (BHV-001); what isn't there needs none.
                scenario("BHV-045", "The source viewer's addresses are not found without a login either")
                        .implementsDeviation("DEV-003")
                        .given(goldenSeed())
                        .when(c -> c.html().openSource("/bugzooky/taglibs.jsp"))
                        .then(landedOn(Screen.NOT_FOUND)),

                // DEV-021 (W3.S4 to W3.S11): the JSPs replaced by Spring pages left the source viewer before it went.
                scenario("BHV-045", "The JSPs replaced by Spring pages can't be shown")
                        .implementsDeviation("DEV-021")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> List.of("/bugzooky/BugList.jsp", "/bugzooky/AddEditBug.jsp", "/bugzooky/BulkAddEditBugs.jsp",
                                "/bugzooky/AdministerBugzooky.jsp", "/bugzooky/Login.jsp", "/bugzooky/Exit.jsp").stream()
                                .map(p -> c.html().openSource(p).screen()).collect(Collectors.toList()))
                        .then(new Expectation<List<Screen>>("NOT_FOUND for each", (screens, c) ->
                                assertThat(screens).containsOnly(Screen.NOT_FOUND).hasSize(6))),

                // DEV-022 (W3.S4): the original showed every user's email address here, with no login (BUG-033).
                scenario("BHV-053", "A JSP asked for directly is not found")
                        .implementsDeviation("DEV-022")
                        .given(goldenSeed())
                        .when(c -> c.html().openAddress("/bugzooky/AdministerBugzooky.jsp"))
                        .then(landedOn(Screen.NOT_FOUND)),

                // DEV-006 (W5.S6): the original kept everything in memory, so a restart lost every change.
                // Only a driver that can restart the app runs it: the PostgreSQL run, and the baseline's.
                scenario("BHV-046", "Changes are kept when the app restarts")
                        .implementsDeviation("DEV-006")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.bugs().save(BugForm.edit(1).shortDescription("Before the restart"));
                            c.restart();
                            c.identity().login("scooby", "scooby");
                            return c.bugs().list();
                        })
                        .then(listRow(1, "keeps the change", r ->
                                assertThat(r.shortDescription()).isEqualTo("Before the restart"))),

                scenario("BHV-056", "The stylesheet and images are served as shipped")
                        .given(goldenSeed())
                        .when(c -> STATIC_TYPES.keySet().stream().filter(n -> !n.endsWith(".js"))
                                .collect(Collectors.toMap(n -> n, n -> c.layout().staticFile(n), (a, b) -> a, LinkedHashMap::new)))
                        .then(new Expectation<Map<String, com.legacytonew.bugzooky.parity.driver.Download>>(
                                "each file's bytes and type", (files, c) -> files.forEach(CrossCuttingScenarios::isServedAsShipped))),

                // DEV-033 (W4.S3, recorded W4.S4): Tomcat 10.1 names the type of a script text/javascript (RFC 9239);
                // Tomcat 9 said application/javascript. Browsers run both.
                scenario("BHV-056", "The script is served as shipped, as text/javascript")
                        .implementsDeviation("DEV-033")
                        .given(goldenSeed())
                        .when(c -> c.layout().staticFile("bugzooky.js"))
                        .then(new Expectation<com.legacytonew.bugzooky.parity.driver.Download>("its bytes and type",
                                (file, c) -> isServedAsShipped("bugzooky.js", file))),

                scenario("BHV-056", "A file that isn't there is not found")
                        .given(goldenSeed())
                        .when(c -> c.layout().staticFile("nothere.css").status())
                        .then(new Expectation<Integer>("404", (status, c) -> assertThat(status).isEqualTo(404))),

                // DEV-011 (W4.S6): the original's pages were at /examples/bugzooky/*.action.
                scenario("BHV-048", "Pages are at clean addresses")
                        .implementsDeviation("DEV-011")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> PATHS.keySet().stream()
                                .collect(Collectors.toMap(s -> s, s -> c.html().pathOf(s), (a, b) -> a, LinkedHashMap::new)))
                        .then(new Expectation<Map<Screen, String>>("paths " + PATHS, (paths, c) ->
                                assertThat(paths).containsExactlyEntriesOf(PATHS))),

                // DEV-011 (W4.S6): a bookmark of the original's still works, sent on for good, the query kept.
                scenario("BHV-048", "A legacy address is sent on to its page for good, the query kept")
                        .implementsDeviation("DEV-011")
                        .given(goldenSeed())
                        .when(c -> List.of(c.html().answerTo("/bugzooky/BugList.action?sort=id"),
                                c.html().answerTo("/bugzooky/SingleBug.action?bug=2"),
                                c.html().answerTo("/bugzooky/SingleBug.action"),
                                c.html().answerTo("/bugzooky/AdministerPeople.action")))
                        .then(new Expectation<List<String>>("each a 301 to the new address", (answers, c) ->
                                assertThat(answers).containsExactly("301 -> /examples/bugs?sort=id", "301 -> /examples/bugs/2",
                                        "301 -> /examples/bugs/new", "301 -> /examples/admin/people"))),

                // DEV-041 (W9.S4): the pages are gone; their addresses, and the original's, open the app.
                scenario("BHV-048", "A page's address, and the original's, lead to the app's screen for it")
                        .implementsDeviation("DEV-041")
                        .onlyIn("API")
                        .given(goldenSeed())
                        .when(c -> List.of(c.api().whereAPageAddressLeads("/bugs"),
                                c.api().whereAPageAddressLeads("/login"),
                                c.api().whereAPageAddressLeads("/bugzooky/SingleBug.action?bug=2"),
                                c.api().whereAPageAddressLeads("/bugzooky/SingleBug.action"),
                                c.api().whereAPageAddressLeads("/bugzooky/AdministerPeople.action"),
                                c.api().whereAPageAddressLeads("/bugzooky/index.jsp")))
                        .then(new Expectation<List<String>>("each ends in the app", (answers, c) ->
                                assertThat(answers).containsExactly("301 -> /examples/app/bugs", "301 -> /examples/app/login",
                                        "301 -> /examples/app/bugs/2", "301 -> /examples/app/bugs/new",
                                        "301 -> /examples/app/admin/people", "302 -> /examples/app/login"))),

                // DEV-042 (W9.S5, ADR-005): the two addresses that aren't a screen's.
                scenario("BHV-048", "The old logout and attachment addresses lead somewhere useful, and a link logs nobody out")
                        .implementsDeviation("DEV-042")
                        .onlyIn("API")
                        .given(goldenSeed())
                        .when(c -> List.of(c.api().whereAPageAddressLeads("/bugzooky/Logout.action"),
                                c.api().whereAPageAddressLeads("/logout"),
                                c.api().whereAPageAddressLeads("/attachment/1/0")))
                        .then(new Expectation<List<String>>("the login screen; for the file, the login and then its bug", (answers, c) ->
                                assertThat(answers).containsExactly("301 -> /examples/app/login", "301 -> /examples/app/login",
                                        "302 -> /examples/app/login?next=/bugs/1"))),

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
}
