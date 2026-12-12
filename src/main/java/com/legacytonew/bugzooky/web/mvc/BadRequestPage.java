package com.legacytonew.bugzooky.web.mvc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.util.HtmlUtils;

/**
 * The HTTP 400 page for a request the pages could never have sent (DEV-010): a short message, no stack
 * trace, no developer report.
 */
public final class BadRequestPage {

    /** A body Tomcat couldn't decode, such as a raw {@code %}. */
    public static final String UNREADABLE = "The request could not be read: its form data is not properly encoded.";
    /** A post over the upload limit (W4.S2): Stripes' 10 MB for the whole post. */
    public static final String TOO_LARGE = "The form is too large to be sent: with its files it may be at most 10 MB.";
    /** A form post without a {@code _sourcePage} that one of the pages wrote. */
    public static final String NOT_FROM_A_PAGE = "This form was not sent from a Bugzooky page, so it can't be processed.";

    private BadRequestPage() {
    }

    /** Writes the page, replacing anything already buffered; a handler calling it then returns no view. */
    public static void write(HttpServletResponse response, String message) throws IOException {
        response.resetBuffer();
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        response.setContentType("text/html;charset=UTF-8");
        byte[] body = ("<!DOCTYPE html>\n<html><head><title>Bugzooky - Bad Request</title></head><body>\n"
                + "<h1>Bad Request</h1>\n<p class=\"message\">" + HtmlUtils.htmlEscape(message) + "</p>\n"
                + "</body></html>\n").getBytes(StandardCharsets.UTF_8);
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
    }
}
