package com.legacytonew.bugzooky.parity.oracle;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** One case per format the legacy app emits (docs/quality-strategy.md, G3), plus the masking rules. */
class NormalizerTest {

    /** "Today" for these tests is 2026-12-10 (so 2026-12-09 is also treated as generated). */
    private final Normalizer n = Normalizer.standard(Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC));

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "Date.toString (no Accept-Language) | <td>Thu Dec 10 04:05:04 GMT 2026</td>  | <td><DATE></td>",
            "Date.toString, offset zone         | <td>Thu Dec 10 04:05:04 GMT+01:00 2026</td> | <td><DATE></td>",
            "Date.toString, other zone name     | <td>Wed Dec 09 23:59:59 PST 2026</td>  | <td><DATE></td>",
            "medium en-US                       | <td>Dec 10, 2026</td>                  | <td><DATE></td>",
            "medium en-GB                       | <td>10 Dec 2026</td>                   | <td><DATE></td>",
            "yesterday counts as generated      | <td>9 Dec 2026</td>                    | <td><DATE></td>",
    })
    void generatedDatesAreMaskedInEveryFormat(String format, String in, String out) {
        assertThat(n.normalize(in)).isEqualTo(out);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "medium en-US             | value=\"Jan 15, 2030\"  | value=\"2030-01-15\"",
            "medium en-GB             | value=\"15 Jan 2030\"   | value=\"2030-01-15\"",
            "en-GB September (CLDR)   | value=\"15 Sept 2030\"  | value=\"2030-09-15\"",
            "en-US September          | value=\"Sep 15, 2030\"  | value=\"2030-09-15\"",
            "Date.toString            | Tue Jan 15 00:00:00 GMT 2030 | 2030-01-15",
    })
    void otherDatesBecomeIsoSoLocalesCompareEqual(String format, String in, String out) {
        assertThat(n.normalize(in)).isEqualTo(out);
    }

    @Test
    void textThatOnlyLooksLikeADateIsLeftAlone() {
        String text = "Bug 10 of 2026 bugs; 31 Feb 2026 is no date; May the force; Component 3, 2026 release";
        assertThat(n.normalize(text)).isEqualTo(text);
    }

    @Test
    void sessionIdsAreMaskedInUrlsAndCookies() {
        assertThat(n.normalize("<a href=\"/examples/bugzooky/BugList.action;jsessionid=8F3A2B1C9D?x=1\">"))
                .isEqualTo("<a href=\"/examples/bugzooky/BugList.action;jsessionid=<SESSION>?x=1\">");
        // BUG-034: the path after the id, and an option's "=text", used to be swallowed with it.
        assertThat(n.normalize("/examples/bugzooky/view;jsessionid=8F3A2B1C9D/bugzooky/Login.jsp=/bugzooky/Login.jsp"))
                .isEqualTo("/examples/bugzooky/view;jsessionid=<SESSION>/bugzooky/Login.jsp=/bugzooky/Login.jsp");
        assertThat(n.normalize("JSESSIONID=8F3A2B1C9D; Path=/examples; HttpOnly"))
                .isEqualTo("JSESSIONID=<SESSION>; Path=/examples; HttpOnly");
    }

    @Test
    void stripesEncryptedFieldsAreMaskedInEitherAttributeOrder() {
        assertThat(n.normalize("<input type=\"hidden\" name=\"_sourcePage\" value=\"Xy9_-ab12==\" />"))
                .isEqualTo("<input type=\"hidden\" name=\"_sourcePage\" value=\"<ENC>\" />");
        assertThat(n.normalize("<input value=\"Qw3rty-_\" type=\"hidden\" name=\"__fp\" />"))
                .isEqualTo("<input value=\"<ENC>\" type=\"hidden\" name=\"__fp\" />");
        assertThat(n.normalize("bug=1&_sourcePage=Xy9%2Fab&__fp=Qw3&save=Save"))
                .isEqualTo("bug=1&_sourcePage=<ENC>&__fp=<ENC>&save=Save");
    }

    @Test
    void otherHiddenFieldsAreNotMasked() {
        String text = "<input name=\"bug\" type=\"hidden\" value=\"1\" /><input name=\"people[0]\" type=\"hidden\" value=\"0\" />";
        assertThat(n.normalize(text)).isEqualTo(text);
    }

    @Test
    void stripesGeneratedElementIdsAreMasked() {
        assertThat(n.normalize("id=\"stripes--1884593310\" ... getElementById('stripes-55366548')"))
                .isEqualTo("id=\"stripes-<ID>\" ... getElementById('stripes-<ID>')");
    }

    @Test
    void stripesFlashScopeKeysAreMasked() {
        assertThat(n.normalize("/examples/bugzooky/BugList.action?__fsk=833294783"))
                .isEqualTo("/examples/bugzooky/BugList.action?__fsk=<FLASH>");
        assertThat(n.normalize("Location: /x?a=1&__fsk=-12")).isEqualTo("Location: /x?a=1&__fsk=<FLASH>");
    }

    @Test
    void csrfTokensAreMasked() {
        assertThat(n.normalize("<input type=\"hidden\" name=\"_csrf\" value=\"a1b2-c3\"/>"))
                .isEqualTo("<input type=\"hidden\" name=\"_csrf\" value=\"<TOKEN>\"/>");
    }

    @Test
    void normalizingIsIdempotent() {
        String page = "<td>Thu Dec 10 04:05:04 GMT 2026</td><input name=\"__fp\" value=\"abc\"/>"
                + "<a href=\"x.action;jsessionid=ABC\">15 Jan 2030</a>";
        String once = n.normalize(page);
        assertThat(n.normalize(once)).isEqualTo(once);
    }

    @Test
    void volatileHeadersAreDroppedAndTheRestNormalized() {
        Map<String, String> h = n.normalizeHeaders(Map.of(
                "Date", List.of("Thu, 10 Dec 2026 04:24:25 GMT"),
                "Content-Length", List.of("1234"),
                "Set-Cookie", List.of("JSESSIONID=ABC123; Path=/examples; HttpOnly"),
                "Location", List.of("http://localhost:8080/examples/bugzooky/BugList.action;jsessionid=ABC123"),
                "Content-Type", List.of("text/html;charset=UTF-8")));

        assertThat(h).containsOnlyKeys("set-cookie", "location", "content-type");
        assertThat(h.get("set-cookie")).isEqualTo("JSESSIONID=<SESSION>; Path=/examples; HttpOnly");
        assertThat(h.get("location")).endsWith("BugList.action;jsessionid=<SESSION>");
    }

    @Test
    void anEditFormsVersionIsReplaced() {
        assertThat(n.normalize("<input name=\"bug.version\" type=\"hidden\" value=\"3\" />"
                + "<input name=\"bugs[12].version\" type=\"hidden\" value=\"0\" /><input name=\"bug\" value=\"3\"/>"))
                .isEqualTo("<input name=\"bug.version\" type=\"hidden\" value=\"<VERSION>\" />"
                        + "<input name=\"bugs[12].version\" type=\"hidden\" value=\"<VERSION>\" /><input name=\"bug\" value=\"3\"/>");
    }
}
