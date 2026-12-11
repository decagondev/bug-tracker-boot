package com.legacytonew.bugzooky.web.mvc;

import java.util.List;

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
     * lists them. Plain text: print them escaped. (The bug list's two errors hold no typed value; a page
     * whose errors do must check whether Stripes has already escaped it.)
     */
    List<String> errors(HttpServletRequest request);

    /** Whether that form's field has an error, so its inputs carry {@code class="error"}. */
    boolean hasErrors(HttpServletRequest request, String fieldName);
}
