package com.legacytonew.bugzooky.parity.scenarios;

import static com.legacytonew.bugzooky.parity.scenario.Givens.goldenSeed;
import static com.legacytonew.bugzooky.parity.scenario.Givens.loggedInAs;
import static com.legacytonew.bugzooky.parity.scenario.Scenario.scenario;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.parity.driver.AttachmentInfo;
import com.legacytonew.bugzooky.parity.driver.Download;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.parity.oracle.AttachmentFixture;
import com.legacytonew.bugzooky.parity.scenario.Expectation;
import com.legacytonew.bugzooky.parity.scenario.Scenario;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalog;

/**
 * Attachments, BHV-028, BHV-030…BHV-032 (W1.S9) and BHV-050 (W1.S10), with the W1.S4 fixtures. Since
 * W3.S7 a bad address is 404 (DEV-002) and every file name reaches the browser (DEV-012).
 */
public final class AttachmentScenarios implements ScenarioCatalog {

    private static final List<AttachmentFixture> ROUND_TRIP = List.of(AttachmentFixture.HELLO_TEXT,
            AttachmentFixture.EMPTY_TEXT, AttachmentFixture.LATIN1_NAME, AttachmentFixture.PNG_IMAGE,
            AttachmentFixture.LARGE_BINARY);

    @Override
    public List<Scenario<?>> scenarios() {
        List<Scenario<?>> scenarios = new ArrayList<>();
        scenarios.add(scenario("BHV-028", "A file saved with the form is listed on the bug")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> {
                    AttachmentFixture f = AttachmentFixture.HELLO_TEXT;
                    assertThat(c.attachments().attach(1, f.fileName(), f.contentType(), f.bytes()).screen())
                            .as("after saving").isEqualTo(Screen.BUG_LIST);
                    return c.attachments().attachments(1);
                })
                .then(new Expectation<List<AttachmentInfo>>("lists hello.txt, 17 bytes, with its preview", (list, c) ->
                        assertThat(list).containsExactly(new AttachmentInfo("hello.txt", 17, "hello attachment\n")))));
        for (AttachmentFixture f : ROUND_TRIP) {
            scenarios.add(roundTrip(f, false));
            scenarios.add(roundTrip(f, true));
        }
        // DEV-019 (W3.S5): the original printed the name and the file's first 30 bytes as markup (BUG-036).
        scenarios.add(scenario("BHV-028", "A file's name and preview are listed as typed")
                .implementsDeviation("DEV-019")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> {
                    c.attachments().attach(1, "<b>notes.html", "text/html", "<b>bold</b> text".getBytes(StandardCharsets.UTF_8));
                    return c.attachments().attachments(1);
                })
                .then(new Expectation<List<AttachmentInfo>>("the tags as text", (list, c) ->
                        assertThat(list).containsExactly(new AttachmentInfo("<b>notes.html", 16, "<b>bold</b> text")))));
        scenarios.add(scenario("BHV-030", "A second file is added after the first, not instead of it")
                .alsoCovers("BHV-028")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> {
                    for (AttachmentFixture f : List.of(AttachmentFixture.HELLO_TEXT, AttachmentFixture.PNG_IMAGE)) {
                        c.attachments().attach(1, f.fileName(), f.contentType(), f.bytes());
                    }
                    return c.attachments().download(1, 1);
                })
                .then(new Expectation<Download>("index 1 is the PNG", (d, c) ->
                        assertThat(d.fileName()).hasValue("pixel.png"))));
        scenarios.add(scenario("BHV-050", "A non-Latin-1 file name round-trips, download included")
                .implementsDeviation("DEV-012")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> {
                    AttachmentFixture f = AttachmentFixture.NON_LATIN1_NAME;
                    c.attachments().attach(1, f.fileName(), f.contentType(), f.bytes());
                    return new Uploaded(c.attachments().attachments(1), c.attachments().download(1, 0));
                })
                .then(new Expectation<Uploaded>("listed under its own name", (u, c) -> assertThat(u.listed())
                        .extracting(AttachmentInfo::name, AttachmentInfo::size)
                        .containsExactly(org.assertj.core.groups.Tuple.tuple("check \u2713 \u65e5\u672c.txt", 25L))))
                .and(new Expectation<Uploaded>("same bytes, saved under its own name", (u, c) -> {
                    assertThat(u.download().bytes()).isEqualTo(AttachmentFixture.NON_LATIN1_NAME.bytes());
                    assertThat(u.download().fileName()).hasValue(AttachmentFixture.NON_LATIN1_NAME.fileName());
                })));
        // BUG-039: without a name the browser showed the file as one of the app's pages, scripts and all.
        scenarios.add(scenario("BHV-050", "An HTML file with a non-Latin-1 name is saved, not shown")
                .implementsDeviation("DEV-012")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> {
                    c.attachments().attach(1, "page \u2713.html", "text/html",
                            "<script>document.title='ran'</script>".getBytes(StandardCharsets.UTF_8));
                    return c.attachments().download(1, 0);
                })
                .then(new Expectation<Download>("downloaded as page \u2713.html", (d, c) ->
                        assertThat(d.fileName()).hasValue("page \u2713.html"))));
        // DEV-046 (W16.S4): 2 MB for the whole request on both back ends, not the original's 10 MB.
        scenarios.add(scenario("BHV-029", "A file over 2 MB is refused and not attached")
                .implementsDeviation("DEV-046")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> new Refusal(c.attachments().attach(1, "big.bin", "application/octet-stream",
                        new byte[2 * 1024 * 1024 + 1]).screen(), c.attachments().attachments(1)))
                .then(new Expectation<Refusal>("refused, on the form, nothing attached", (r, c) -> {
                    assertThat(r.screen()).isEqualTo(Screen.BUG_FORM);
                    assertThat(r.listed()).isEmpty();
                })));
        scenarios.add(scenario("BHV-030", "A file just under 2 MB is kept byte for byte")
                .implementsDeviation("DEV-046")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> {
                    byte[] bytes = new byte[2 * 1024 * 1024 - 1000];
                    for (int i = 0; i < bytes.length; i++) {
                        bytes[i] = (byte) (i * 7 + 3);
                    }
                    c.attachments().attach(1, "under.bin", "application/octet-stream", bytes);
                    return new Kept(bytes, c.attachments().download(1, 0));
                })
                .then(new Expectation<Kept>("the same bytes back", (k, c) ->
                        assertThat(k.download().bytes()).isEqualTo(k.sent()))));
        scenarios.add(scenario("BHV-031", "Downloading from a bug with no attachments is not found")
                .implementsDeviation("DEV-002")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> c.attachments().download(0, 0))
                .then(notFound()));
        scenarios.add(scenario("BHV-031", "Downloading past the last attachment is not found")
                .implementsDeviation("DEV-002")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> {
                    AttachmentFixture f = AttachmentFixture.HELLO_TEXT;
                    c.attachments().attach(1, f.fileName(), f.contentType(), f.bytes());
                    return c.attachments().download(1, 5);
                })
                .then(notFound()));
        scenarios.add(scenario("BHV-032", "Downloading without logging in goes to login")
                .given(goldenSeed())
                .when(c -> c.attachments().download(0, 0))
                .then(new Expectation<Download>("shows the login screen, no file", (d, c) -> {
                    assertThat(d.page()).as("page shown").hasValue(Screen.LOGIN);
                    assertThat(d.bytes()).as("bytes").isEmpty();
                })));
        return scenarios;
    }

    /**
     * BHV-030: listed with name, size and preview; downloaded byte for byte with type and name. The pages
     * add ";charset=UTF-8" to the type, as Stripes did; the API serves the type the file came with (DEV-038), and
     * so does the app, whose links download from it.
     */
    private static Scenario<?> roundTrip(AttachmentFixture f, boolean api) {
        byte[] bytes = f.bytes();
        String preview = f.contentType().startsWith("text")
                ? new String(bytes, 0, Math.min(30, bytes.length), StandardCharsets.UTF_8)
                : "[Binary File]";
        String type = api ? f.contentType() : f.contentType() + ";charset=UTF-8";
        Scenario.Draft draft = api
                ? scenario("BHV-030", "Attachment " + f.fileName() + " round-trips through the API with its own type")
                        .implementsDeviation("DEV-038").onlyIn("API").onlyIn("SPA")
                : scenario("BHV-030", "Attachment " + f.fileName() + " round-trips").exceptIn("API", "DEV-038")
                        .exceptIn("SPA", "DEV-038");
        return draft
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> {
                    c.attachments().attach(1, f.fileName(), f.contentType(), bytes);
                    return new Uploaded(c.attachments().attachments(1), c.attachments().download(1, 0));
                })
                .then(new Expectation<Uploaded>("listed as \"" + f.fileName() + " (" + bytes.length + " bytes)\" with its preview",
                        (u, c) -> assertThat(u.listed()).containsExactly(new AttachmentInfo(f.fileName(), bytes.length, preview))))
                .and(new Expectation<Uploaded>("downloads the same bytes as " + type + " named " + f.fileName(),
                        (u, c) -> assertThat(u.download()).isEqualTo(new Download(200, bytes, type, Optional.of(f.fileName())))));
    }

    /** BHV-031: HTTP 404 since W3.S7 (DEV-002); the legacy app answered 500. */
    private static Expectation<Download> notFound() {
        return new Expectation<>("HTTP 404, no file", (d, c) -> {
            assertThat(d.status()).as("status").isEqualTo(404);
            assertThat(d.fileName()).as("file name").isEmpty();
        });
    }

    private record Refusal(Screen screen, List<AttachmentInfo> listed) {
    }

    private record Kept(byte[] sent, Download download) {
    }

    private record Uploaded(List<AttachmentInfo> listed, Download download) { }
}
