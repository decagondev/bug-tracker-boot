package com.legacytonew.bugzooky.web.mvc;

import java.util.List;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;

/**
 * The legacy form plumbing a Spring page needs, kept as the Stripes pages had it so their addresses and
 * fields don't change: the hidden fields a form carries, a confirmation kept for the page a redirect goes
 * to, the check that a post came from one of the pages, and the file sent with a form. Implemented in
 * {@code web.legacy} ({@code SealedLegacyForms}, since W4.S2 without Stripes); this module sees only plain
 * values.
 */
public interface LegacyForms {

    /** The value of a form's {@code _sourcePage} field: the page a post came from (Stripes sent the user back there on an error). */
    String sourcePage(String path);

    /** The value of a form's {@code __fp} field, naming the form's own fields (Stripes read it for unticked boxes; kept so the forms stay the same). */
    String fieldsPresent(List<String> fieldNames);

    /**
     * The confirmations to show, like {@code <stripes:messages/>}: the ones saved for this request
     * before a redirect (the {@code __fsk} flash scope) or added in it. Plain text.
     */
    List<String> messages(HttpServletRequest request);

    /**
     * Keeps a confirmation, plain text, for the page a redirect goes to, as Stripes' flash scope kept it until W4.S2
     * (W3.S13: registration's thanks); returns the query parameter naming it, {@code __fsk=…}, for the
     * redirect's address. {@link #messages} reads it there.
     */
    String keepForRedirect(HttpServletRequest request, String message);

    /**
     * Whether a form post carries a {@code _sourcePage} that one of the pages wrote: missing, blank or forged
     * means a page could never have sent it (DEV-010).
     */
    boolean sentFromAPage(HttpServletRequest request);

    /**
     * The file sent in a form's file field, if one was chosen.
     */
    Optional<Upload> upload(HttpServletRequest request, String fieldName) throws java.io.IOException;

    /** A file sent with a form: its name and content type as the browser gave them, and its bytes. */
    record Upload(String fileName, String contentType, byte[] data) {
    }
}
