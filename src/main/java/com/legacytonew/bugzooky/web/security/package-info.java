/**
 * Spring Security for the legacy pages (W4.S5, ADR-012): who must log in, how a login is kept, and CSRF
 * tokens. Pages keep their addresses, fields and messages; {@code @PublicEndpoint} on a handler still says
 * what needs no login.
 */
package com.legacytonew.bugzooky.web.security;
