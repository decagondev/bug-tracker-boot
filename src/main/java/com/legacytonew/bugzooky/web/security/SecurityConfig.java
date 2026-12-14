package com.legacytonew.bugzooky.web.security;

import com.legacytonew.bugzooky.web.problem.ApiProblemResponses;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.firewall.StrictHttpFirewall;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * The filter chain (W4.S5, ADR-012): {@link PublicEndpointAuthorization} decides who must log in; the API
 * logs people in through {@link Logins}; a write needs the CSRF token ({@link CsrfRequired}). A request
 * refused gets a problem document from the API (401 not logged in, 403 refused) and the bare status
 * anywhere else. Spring Security's own login, logout and saved requests aren't used: the React app has its
 * own login screen and the API its own endpoints. Until W9.S4 the pages had theirs here too.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** The test profile's reset hook ({@code TestResetController}), posted by the tests without a page. */
    private static final String TEST_RESET = "/__test/reset";

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, SecurityContextRepository contexts, CsrfTokenRepository tokens,
            @Qualifier("requestMappingHandlerMapping") ObjectProvider<RequestMappingHandlerMapping> mappings)
            throws Exception {
        HandlerLookup handlers = new HandlerLookup(mappings);
        // The token is made when a request starts, so the first answer of any kind sets its cookie, and the
        // header carries the cookie's value as it is: a header is never part of a page, so masking it (as
        // the pages' forms did until W9.S4) would protect nothing.
        CsrfTokenRequestAttributeHandler eagerTokens = new CsrfTokenRequestAttributeHandler();
        eagerTokens.setCsrfRequestAttributeName(null);
        return http
                .authorizeHttpRequests(a -> a
                        .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
                        .anyRequest().access(new PublicEndpointAuthorization(handlers)))
                .securityContext(c -> c.securityContextRepository(contexts))
                .csrf(c -> c.csrfTokenRepository(tokens).csrfTokenRequestHandler(eagerTokens)
                        .requireCsrfProtectionMatcher(new CsrfRequired(handlers, TEST_RESET)))
                // The API answers with problems (W6.S1); nothing else here needs a login.
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(apiOr(HttpStatus.UNAUTHORIZED, "Log in to use the API."))
                        .accessDeniedHandler(refused()))
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .build();
    }

    /** Not logged in: a 401 problem. Only the API needs a login, now that the pages are gone (W9.S4). */
    private static AuthenticationEntryPoint apiOr(HttpStatus status, String detail) {
        return (request, response, e) -> answer(request, response, status, detail);
    }

    /** Refused, such as a write without the CSRF token: a 403 problem. */
    private static AccessDeniedHandler refused() {
        return (request, response, e) -> answer(request, response, HttpStatus.FORBIDDEN, "This request was refused.");
    }

    private static void answer(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String detail)
            throws IOException {
        ApiProblemResponses.write(request, response, status, detail);
    }

    /**
     * Spring Security's firewall, letting a {@code ;jsessionid=…} through: the original wrote one into its
     * addresses for a browser that refused cookies (BHV-002), so an old bookmark may carry it. The address
     * is sent on without it ({@code LegacyAddresses}); nothing writes session ids into addresses any more.
     */
    @Bean
    WebSecurityCustomizer sessionIdsInOldBookmarks() {
        StrictHttpFirewall firewall = new StrictHttpFirewall();
        firewall.setAllowSemicolon(true);
        return web -> web.httpFirewall(firewall);
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /**
     * The token lives in a cookie the app's own scripts can read (not HttpOnly, W6.S8): the SPA and Swagger
     * UI send it back in the {@code X-XSRF-TOKEN} header. Another site can't read the cookie, so a request
     * it makes can't carry the token.
     */
    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository tokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
        tokens.setCookieCustomizer(c -> c.sameSite("Lax"));
        return tokens;
    }

    /** BCrypt (RISK-001); the work factor is lower in the tests, which hash the seed's passwords often. */
    @Bean
    PasswordEncoder passwordEncoder(@Value("${bugzooky.security.bcrypt-strength:10}") int strength) {
        return new BCryptPasswordEncoder(strength);
    }
}
