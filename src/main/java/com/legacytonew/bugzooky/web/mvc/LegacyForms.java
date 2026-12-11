package com.legacytonew.bugzooky.web.mvc;

import java.util.List;
import java.util.Optional;

import javax.servlet.http.HttpServletRequest;

/**
 * What a Spring page needs from Stripes while Stripes is still in the app (until Wave 4): the hidden
 * fields a Stripes form must carry, the confirmations and errors Stripes leaves in the request for the
 * page it redirects or forwards to, and, for a form Spring saves, Stripes' check of its hidden field and
 * the file Stripes' filter already read from it. Implemented in {@code web.legacy}, the only module that
 * may use Stripes; this module sees only plain values.
 */
public interface LegacyForms {

    /** The value of a form's {@code _sourcePage} field: where Stripes sends the user back on an error. */
    String sourcePage(String path);

    /** The value of a form's {@code __fp} field, naming the form's own fields (Stripes' checkbox handling). */
    String fieldsPresent(List<String> fieldNames);

    /**
     * The confirmations to show, like {@code <stripes:messages/>}: the ones saved for this request
     * before a redirect (the {@code __fsk} flash scope) or added in it. Plain text.
     */
    List<String> messages(HttpServletRequest request);

    /**
     * The validation errors of the Stripes form that forwarded here, in the order {@code <stripes:errors/>}
     * lists them. HTML, as {@code <stripes:errors/>} wrote it: Stripes escapes the typed value it puts in
     * a message ("The value (&amp;lt;i&amp;gt;) entered…"), and a message may hold markup of its own, so
     * print them as they are.
     */
    List<String> errors(HttpServletRequest request);

    /** Whether that form's field has an error, so its inputs carry {@code class="error"}. */
    boolean hasErrors(HttpServletRequest request, String fieldName);

    /**
     * Whether a form post carries a {@code _sourcePage} that Stripes wrote: missing, blank or forged
     * means a page could never have sent it (DEV-010).
     */
    boolean sentFromAPage(HttpServletRequest request);

    /**
     * The file sent in a form's file field, if one was chosen. Stripes' filter reads every upload to a
     * {@code .action} address before Spring sees the request, so Spring reads it from there.
     */
    Optional<Upload> upload(HttpServletRequest request, String fieldName) throws java.io.IOException;

    /** A file sent with a form: its name and content type as the browser gave them, and its bytes. */
    record Upload(String fileName, String contentType, byte[] data) {
    }
}
