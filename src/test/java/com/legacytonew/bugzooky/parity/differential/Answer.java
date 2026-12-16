package com.legacytonew.bugzooky.parity.differential;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import com.legacytonew.bugzooky.support.Page;

/**
 * One answer of a back end, as the differential run compares it (W17.S3): the request it answered, below the
 * context path; its status and type; the headers a client acts on; and its body's bytes.
 */
record Answer(String request, int status, String contentType, Map<String, String> headers, byte[] body) {

    /** The headers a client acts on: where a new thing is, what an address takes, and a download's name. */
    static final String[] COMPARED = {"Location", "Allow", "Accept", "Content-Disposition"};

    Answer {
        headers = Map.copyOf(headers);
        body = body.clone();
    }

    static Answer of(Page page, String contextPath) {
        String path = page.uri().getRawPath();
        if (path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        String query = page.uri().getRawQuery();
        Map<String, String> headers = new LinkedHashMap<>();
        for (String name : COMPARED) {
            page.header(name).ifPresent(value -> headers.put(name, value.replaceFirst("^https?://[^/]+", "")));
        }
        return new Answer(page.method() + " " + path + (query == null ? "" : "?" + query), page.status(),
                page.header("Content-Type").orElse(""), headers, page.bytes());
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Answer a && request.equals(a.request) && status == a.status
                && contentType.equals(a.contentType) && headers.equals(a.headers) && Arrays.equals(body, a.body);
    }

    @Override
    public int hashCode() {
        return request.hashCode() * 31 + Arrays.hashCode(body);
    }
}
