package com.legacytonew.bugzooky.web.mvc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import javax.servlet.ServletResponse;
import javax.servlet.ServletResponseWrapper;
import javax.servlet.http.HttpServletResponse;

import org.springframework.web.util.HtmlUtils;

/**
 * The HTTP 400 page for a request the pages could never have sent (DEV-010): a short message, no stack
 * trace, no developer report.
 */
public final class BadRequestPage {

    /** A body Tomcat couldn't decode, such as a raw {@code %}. */
    public static final String UNREADABLE = "The request could not be read: its form data is not properly encoded.";
    /** A Stripes form post without Stripes' hidden {@code _sourcePage} field. */
    public static final String NOT_FROM_A_PAGE = "This form was not sent from a Bugzooky page, so it can't be processed.";

    private BadRequestPage() {
    }

    /**
     * The same page from a Spring handler, written to the response beneath any wrappers: Stripes'
     * DynamicMappingFilter wraps the response and turns any status a handler sets into the container's
     * error page, dropping the body. Goes with Stripes (Wave 4).
     */
    public static void writeBeneathWrappers(HttpServletResponse response, String message) throws IOException {
        ServletResponse inner = response;
        while (inner instanceof ServletResponseWrapper) {
            inner = ((ServletResponseWrapper) inner).getResponse();
        }
        write((HttpServletResponse) inner, message);
    }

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
