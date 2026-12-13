package com.legacytonew.bugzooky.web.problem;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;

/**
 * W6.S1: refusals of an API request made before Spring MVC runs, as RFC 9457 problems instead of the
 * legacy pages' login redirect or error pages: Spring Security's (W6.S1) and an unreadable or oversized
 * body's (W6.S6). Written by hand, since nothing of Spring MVC has run yet.
 */
public final class ApiProblemResponses {

    private static final String API = "/api/";

    private ApiProblemResponses() {
    }

    public static boolean isApi(HttpServletRequest request) {
        return request.getServletPath().startsWith(API);
    }

    public static void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String detail)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"" + json(status.getReasonPhrase())
                + "\",\"status\":" + status.value() + ",\"detail\":\"" + json(detail) + "\",\"instance\":\""
                + json(request.getRequestURI()) + "\"}");
    }

    /** The text as a JSON string's contents. */
    static String json(String text) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c < 0x20) {
                out.append(String.format("\\u%04x", (int) c));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
