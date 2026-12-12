package com.legacytonew.bugzooky.web.legacy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import java.util.List;

import com.legacytonew.bugzooky.web.mvc.LegacyForms.Upload;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockMultipartHttpServletRequest;

/** The Stripes-free form fields, flash and uploads (W4.S2), below what a page test can reach. */
class SealedLegacyFormsTest {

    private final SealedLegacyForms forms = new SealedLegacyForms("test-key");

    @Test
    void aSealedValueOpensToWhatWasSealedAndIsDifferentEachTime() {
        String once = forms.sourcePage("/bugzooky/BugList.action");
        String twice = forms.sourcePage("/bugzooky/BugList.action");

        assertThat(forms.open(once)).contains("/bugzooky/BugList.action");
        assertThat(once).isNotEqualTo(twice).matches("[A-Za-z0-9_-]+");
        assertThat(forms.open(forms.fieldsPresent(List.of("bugs", "bugIds")))).contains("bugs||bugIds||");
        assertThat(forms.open(forms.fieldsPresent(List.of()))).contains("");
        assertThat(forms.open(forms.seal("Ünïcode ✓"))).contains("Ünïcode ✓");
    }

    @Test
    void aValueNotSealedHereDoesNotOpen() {
        String sealed = forms.seal("/bugzooky/BugList.action");
        byte[] bytes = Base64.getUrlDecoder().decode(sealed);
        bytes[bytes.length - 1] ^= 1;

        assertThat(forms.open(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes))).as("changed").isEmpty();
        assertThat(new SealedLegacyForms("another-key").open(sealed)).as("another key").isEmpty();
        assertThat(forms.open("not base64!")).isEmpty();
        assertThat(forms.open("AAAAAAAAAAAAAAAA")).as("no more than an IV").isEmpty();
        assertThat(forms.open("")).isEmpty();
        assertThat(forms.open(null)).isEmpty();
    }

    @Test
    void onlyASealedNonBlankSourcePageIsFromAPage() {
        assertThat(forms.sentFromAPage(withSourcePage(null))).isFalse();
        assertThat(forms.sentFromAPage(withSourcePage(""))).isFalse();
        assertThat(forms.sentFromAPage(withSourcePage("/bugzooky/BugList.action"))).as("in clear").isFalse();
        assertThat(forms.sentFromAPage(withSourcePage(forms.seal(" ")))).as("sealed but blank").isFalse();
        assertThat(forms.sentFromAPage(withSourcePage(forms.sourcePage("/bugzooky/BugList.action")))).isTrue();
    }

    private static MockHttpServletRequest withSourcePage(String value) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (value != null) {
            request.addParameter("_sourcePage", value);
        }
        return request;
    }

    @Test
    void aKeptMessageIsShownOnceWhereTheRedirectGoes() {
        MockHttpSession session = new MockHttpSession();
        MockHttpServletRequest saving = new MockHttpServletRequest();
        saving.setSession(session);
        String first = forms.keepForRedirect(saving, "Thanks, one");
        String second = forms.keepForRedirect(saving, "Thanks, two");

        assertThat(first).matches("__fsk=\\d+").isNotEqualTo(second);
        assertThat(forms.messages(arriving(session, first))).containsExactly("Thanks, one");
        assertThat(forms.messages(arriving(session, first))).as("once").isEmpty();
        assertThat(forms.messages(arriving(session, "__fsk=12345"))).as("unknown").isEmpty();
        assertThat(forms.messages(arriving(session, second))).containsExactly("Thanks, two");
        assertThat(forms.messages(arriving(new MockHttpSession(), second))).as("another session").isEmpty();
        assertThat(forms.messages(new MockHttpServletRequest())).as("no session").isEmpty();
        MockHttpServletRequest noKey = new MockHttpServletRequest();
        noKey.setSession(session);
        assertThat(forms.messages(noKey)).isEmpty();
    }

    @Test
    void keepingAMessageStartsASessionIfNeeded() {
        MockHttpServletRequest saving = new MockHttpServletRequest();
        String key = forms.keepForRedirect(saving, "Thanks");

        assertThat(forms.messages(arriving((MockHttpSession) saving.getSession(false), key))).containsExactly("Thanks");
    }

    private static MockHttpServletRequest arriving(MockHttpSession session, String query) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        request.addParameter("__fsk", query.substring("__fsk=".length()));
        return request;
    }

    @Test
    void anUploadIsReadAsTheBrowserSentIt() throws Exception {
        MockMultipartHttpServletRequest request = new MockMultipartHttpServletRequest();
        request.addFile(new MockMultipartFile("newAttachment", "notes ✓.txt", "text/plain", new byte[] {1, 2, 3}));
        request.addFile(new MockMultipartFile("empty", "empty.txt", "text/plain", new byte[0]));
        request.addFile(new MockMultipartFile("none", "", "application/octet-stream", new byte[0]));

        Upload upload = forms.upload(request, "newAttachment").orElseThrow();
        assertThat(List.of(upload.fileName(), upload.contentType())).containsExactly("notes ✓.txt", "text/plain");
        assertThat(upload.data()).containsExactly(1, 2, 3);
        assertThat(forms.upload(request, "empty")).as("an empty file is still a file").isPresent();
        assertThat(forms.upload(request, "none")).as("no file chosen").isEmpty();
        assertThat(forms.upload(request, "missing")).isEmpty();
        assertThat(forms.upload(new MockHttpServletRequest(), "newAttachment")).as("not multipart").isEmpty();
    }

    @Test
    void aStepThatCannotFailIsReportedIfItDoes() {
        assertThatThrownBy(() -> SealedLegacyForms.certain(() -> {
            throw new java.security.NoSuchAlgorithmException("gone");
        })).isInstanceOf(IllegalStateException.class).hasMessageContaining("gone");
    }
}
