package com.legacytonew.bugzooky.web.security;

import com.legacytonew.bugzooky.web.problem.ApiProblemResponses;
import jakarta.servlet.DispatcherType;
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
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.firewall.StrictHttpFirewall;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * The filter chain (W4.S5, ADR-012): {@link PublicEndpointAuthorization} decides who must log in and
 * {@link LoginPageEntryPoint} sends them to the login page; the pages log people in through {@link Logins};
 * a post a page would act on needs the CSRF token ({@link CsrfRequired}), and one without it is refused as not sent from a page
 * ({@link NotFromAPageHandler}). Spring Security's own login, logout and saved requests aren't used: the
 * legacy pages keep their addresses, fields and messages.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** The test profile's reset hook ({@code TestResetController}), posted by the tests without a page. */
    private static final String TEST_RESET = "/__test/reset";

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, SecurityContextRepository contexts, CsrfTokenRepository tokens,
            @Qualifier("requestMappingHandlerMapping") ObjectProvider<RequestMappingHandlerMapping> mappings,
            LocaleResolver locales) throws Exception {
        HandlerLookup handlers = new HandlerLookup(mappings);
        // The token is made when a request starts, not when a form first asks for it: by then the page may
        // be partly sent, too late to set its cookie.
        CsrfTokenRequestHandler eagerTokens = new HeaderOrMaskedCsrfTokens();
        return http
                .authorizeHttpRequests(a -> a
                        .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
                        .anyRequest().access(new PublicEndpointAuthorization(handlers)))
                .securityContext(c -> c.securityContextRepository(contexts))
                .csrf(c -> c.csrfTokenRepository(tokens).csrfTokenRequestHandler(eagerTokens)
                        .requireCsrfProtectionMatcher(new CsrfRequired(handlers, TEST_RESET)))
                // As the original, a session's id goes into the pages' addresses for a browser that refuses
                // cookies (BHV-002); a login gives the session a new one (BUG-047).
                .sessionManagement(s -> s.enableSessionUrlRewriting(true))
                // The API answers with problems, not the login page or the legacy refusal page (W6.S1).
                .exceptionHandling(e -> e.authenticationEntryPoint(apiOr(new LoginPageEntryPoint(locales)))
                        .accessDeniedHandler(apiOr(new NotFromAPageHandler())))
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .build();
    }

    /** An API request not logged in gets a 401 problem; any other goes to {@code pages}. */
    private static AuthenticationEntryPoint apiOr(AuthenticationEntryPoint pages) {
        return (request, response, e) -> {
            if (ApiProblemResponses.isApi(request)) {
                ApiProblemResponses.write(request, response, HttpStatus.UNAUTHORIZED, "Log in to use the API.");
            } else {
                pages.commence(request, response, e);
            }
        };
    }

    /** An API request refused, such as a post without the CSRF token, gets a 403 problem; any other goes to {@code pages}. */
    private static AccessDeniedHandler apiOr(AccessDeniedHandler pages) {
        return (request, response, e) -> {
            if (ApiProblemResponses.isApi(request)) {
                ApiProblemResponses.write(request, response, HttpStatus.FORBIDDEN, "This request was refused.");
            } else {
                pages.handle(request, response, e);
            }
        };
    }

    /**
     * Spring Security's firewall, letting through the {@code ;jsessionid=…} the pages write into their
     * addresses for a browser that refuses cookies, as the original's did (BHV-002); its other checks stay.
     */
    @Bean
    WebSecurityCustomizer sessionIdsInAddresses() {
        StrictHttpFirewall firewall = new StrictHttpFirewall();
        firewall.setAllowSemicolon(true);
        return web -> web.httpFirewall(firewall);
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /**
     * The token lives in a cookie, matched against the form's field or the API's header: a page left open
     * past its session can still be posted, as on the original (a login, or registration starting again),
     * while a post from another site, which can't read the cookie, can't carry the token. Since W6.S8 the
     * app's own scripts can read it (not HttpOnly), so the SPA and Swagger UI send it back in the
     * {@code X-XSRF-TOKEN} header; other sites still can't read it, and the pages' forms carry it masked.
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
