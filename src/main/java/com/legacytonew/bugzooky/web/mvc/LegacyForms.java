package com.legacytonew.bugzooky.web.mvc;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.servlet.http.HttpServletRequest;

/**
 * What a Spring page needs from Stripes while Stripes still handles its forms (until Wave 4): the
 * hidden fields a Stripes form must carry, and the confirmations and errors Stripes leaves in the
 * request for the page it redirects or forwards to. Implemented in {@code web.legacy}, the only module
 * that may use Stripes; this module sees only plain strings.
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

    /** The fields of that form with errors; not its form-wide (global) errors. */
    Set<String> fieldsInError(HttpServletRequest request);

    /**
     * A property of the Stripes ActionBean that forwarded here, after Stripes bound the request to it:
     * the bug a failed save was editing, say. Empty when nothing forwarded, or the value isn't a
     * {@code type}.
     */
    <T> Optional<T> boundValue(HttpServletRequest request, String property, Class<T> type);
}
