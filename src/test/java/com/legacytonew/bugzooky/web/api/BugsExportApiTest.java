package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * W20.S4 (US-40): {@code GET /api/v1/bugs/export} gives every bug the list's filters and sort match, not a page
 * of them, as a CSV file: a byte-order mark, a header row, CRLF line ends, a field quoted when it holds a comma,
 * a quote or a line break, and a text that starts like a formula made harmless with a leading apostrophe.
 */
class BugsExportApiTest extends BugzookyWebTest {

    private static final String EXPORT = ApiPaths.BASE + "/bugs/export";
    private static final String HEADER =
            "ID,Short description,Status,Priority,Component,Owner,Opened,Changed,Due date,Percent complete";

    private static List<String> lines(Page page) {
        assertThat(page.status()).as(page.body()).isEqualTo(200);
        assertThat(page.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("text/csv"));
        assertThat(page.header("Content-Disposition")).hasValue("attachment; filename=\"bugs.csv\"");
        assertThat(page.body()).startsWith("\uFEFF").endsWith("\r\n");
        return Arrays.asList(page.body().substring(1).split("\r\n", -1)).subList(0, page.body().split("\r\n").length);
    }

    private static List<String> ids(List<String> lines) {
        return lines.stream().skip(1).map(l -> l.substring(0, l.indexOf(','))).toList();
    }

    @Test
    void givesEveryMatchingBugWithTheListsFiltersAndSortAndAHeader() {
        loginAsScooby();

        List<String> all = lines(web.get(EXPORT));
        assertThat(all.get(0)).isEqualTo(HEADER);
        assertThat(ids(all)).containsExactly("0", "1", "2", "3", "4");
        assertThat(all.get(4)).startsWith("3,Oh good lord - I found a fourth bug.,New,Critical,Component 3,scooby,");

        assertThat(ids(lines(web.get(EXPORT + "?status=New&sort=id,desc")))).containsExactly("4", "3", "2");
        assertThat(ids(lines(web.get(EXPORT + "?q=fourth")))).containsExactly("3");
        assertThat(ids(lines(web.get(EXPORT + "?ownerId=999")))).isEmpty();
    }

    @Test
    void isNotPagedEvenPastAPagesWorth() {
        loginAsScooby();
        for (int i = 0; i < 101; i++) {
            assertThat(web.json("POST", ApiPaths.BASE + "/bugs", "{\"shortDescription\": \"Filed " + i
                    + "\", \"longDescription\": \"Filed to fill more than a page of the export\", \"priority\": \"Low\", \"status\": \"New\"}")
                    .status()).isEqualTo(201);
        }

        assertThat(ids(lines(web.get(EXPORT)))).hasSize(106);
    }

    @Test
    void quotesWhatNeedsItAndDisarmsFormulas() {
        loginAsScooby();
        web.json("POST", ApiPaths.BASE + "/bugs", """
                {"shortDescription": "Crash, then \\"hang\\"", "longDescription": "Commas and quotes in the title",
                 "priority": "Low", "status": "New"}""");
        web.json("POST", ApiPaths.BASE + "/bugs", """
                {"shortDescription": "=HYPERLINK(\\"x\\")", "longDescription": "A title that looks like a formula",
                 "priority": "Low", "status": "New"}""");

        List<String> lines = lines(web.get(EXPORT + "?priority=Low"));

        assertThat(lines.get(1)).startsWith("5,\"Crash, then \"\"hang\"\"\",New,Low,,,");
        assertThat(lines.get(2)).startsWith("6,\"'=HYPERLINK(\"\"x\"\")\",New,Low,,,");
    }

    @Test
    void refusesWhatTheListRefuses() {
        loginAsScooby();

        Page refused = web.get(EXPORT + "?sort=nonsense");

        assertThat(refused.status()).isEqualTo(400);
        assertThat(refused.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        // It has no pages, so a page it is given is no concern of it.
        assertThat(web.get(EXPORT + "?page=abc").status()).isEqualTo(200);
    }
}
