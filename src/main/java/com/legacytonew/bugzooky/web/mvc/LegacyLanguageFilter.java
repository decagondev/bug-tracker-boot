package com.legacytonew.bugzooky.web.mvc;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.LocaleResolver;

/**
 * Declares the server's language (Content-Language) on every response to a {@code .action} address,
 * redirects, refusals and "not found" included, as Stripes' filter did before anything else ran (BHV-049,
 * BUG-019, preserved). The Spring pages declare it when they render; this covers the responses that render
 * nothing. Stripes itself went in W4.S2.
 */
public class LegacyLanguageFilter extends OncePerRequestFilter {

    private final LocaleResolver locales;

    public LegacyLanguageFilter(LocaleResolver locales) {
        this.locales = locales;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setLocale(locales.resolveLocale(request));
        chain.doFilter(request, response);
    }
}
