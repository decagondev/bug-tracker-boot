package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** W20.S4: the bug list as CSV, as RFC 4180 has it, with formulas disarmed and numbers as JavaScript writes them. */
class BugsCsvTest {

    @Test
    void writesAByteOrderMarkTheHeaderAndARowPerBugWithCrlf() {
        BugSummaryDto bug = new BugSummaryDto(7, "Crash", "New", "Low", new ComponentDto(2, "Parser"),
                new PersonDto(0, "scooby", "Scooby", "Doo", "s@example.test"), Instant.parse("2026-11-10T09:00:00Z"),
                LocalDate.parse("2026-12-31"), 25f, Instant.parse("2026-12-16T09:00:00.120Z"), List.of("ui"),
                List.of(3));
        BugSummaryDto bare = new BugSummaryDto(8, "Bare", "Closed", "High", null, null, null, null, null, null, List.of(),
                List.of());

        assertThat(BugsCsv.of(List.of(bug, bare))).isEqualTo("\uFEFF" + BugsCsv.HEADER + "\r\n"
                + "7,Crash,New,Low,Parser,scooby,2026-11-10T09:00:00Z,2026-12-16T09:00:00.120Z,2026-12-31,25\r\n"
                + "8,Bare,Closed,High,,,,,,\r\n");
        assertThat(BugsCsv.of(List.of())).isEqualTo("\uFEFF" + BugsCsv.HEADER + "\r\n");
    }

    @Test
    void quotesAFieldWithACommaAQuoteALineBreakOrAnEdgeSpace() {
        assertThat(BugsCsv.text("plain words")).isEqualTo("plain words");
        assertThat(BugsCsv.text("a,b")).isEqualTo("\"a,b\"");
        assertThat(BugsCsv.text("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(BugsCsv.text("one\ntwo")).isEqualTo("\"one\ntwo\"");
        assertThat(BugsCsv.text("one\rtwo")).isEqualTo("\"one\rtwo\"");
        assertThat(BugsCsv.text(" lead")).isEqualTo("\" lead\"");
        assertThat(BugsCsv.text("trail ")).isEqualTo("\"trail \"");
        assertThat(BugsCsv.text(null)).isEmpty();
    }

    @Test
    void disarmsATextThatStartsLikeAFormula() {
        for (String start : List.of("=", "+", "-", "@", "\t")) {
            assertThat(BugsCsv.text(start + "1")).isEqualTo(start.equals("\t") ? "'\t1" : "'" + start + "1");
        }
        assertThat(BugsCsv.text("\rx")).isEqualTo("\"'\rx\"");
        assertThat(BugsCsv.text("a=b")).isEqualTo("a=b");
    }

    @Test
    void writesNumbersAsJavaScriptDoes() {
        assertThat(BugsCsv.number(25f)).isEqualTo("25");
        assertThat(BugsCsv.number(0f)).isEqualTo("0");
        assertThat(BugsCsv.number(33.5f)).isEqualTo("33.5");
        assertThat(BugsCsv.number(100f)).isEqualTo("100");
        assertThat(BugsCsv.number(null)).isEmpty();
    }
}
