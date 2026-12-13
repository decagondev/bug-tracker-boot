package com.legacytonew.bugzooky.web.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.function.Supplier;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;

/**
 * How a request shows its CSRF token (W6.S8). The pages' forms carry it masked, a new mask each time, so a
 * page's bytes never repeat it (BREACH); that stays. The SPA and Swagger UI read the {@code XSRF-TOKEN}
 * cookie and send its value as it is in the {@code X-XSRF-TOKEN} header, which is also accepted: a header is
 * never part of a page, so masking it protects nothing. A masked token in the header still works. The token
 * is made when a request starts, not when a form first asks for it: by then the page may be partly sent,
 * too late to set its cookie.
 */
final class HeaderOrMaskedCsrfTokens implements CsrfTokenRequestHandler {

    private final XorCsrfTokenRequestAttributeHandler masked = new XorCsrfTokenRequestAttributeHandler();

    HeaderOrMaskedCsrfTokens() {
        masked.setCsrfRequestAttributeName(null); // eager: see the class comment
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> token) {
        masked.handle(request, response, token);
    }

    @Override
    public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken token) {
        String header = request.getHeader(token.getHeaderName());
        if (header != null && MessageDigest.isEqual(header.getBytes(StandardCharsets.UTF_8),
                token.getToken().getBytes(StandardCharsets.UTF_8))) { // in constant time, as CsrfFilter compares
            return header;
        }
        return masked.resolveCsrfTokenValue(request, token);
    }
}
