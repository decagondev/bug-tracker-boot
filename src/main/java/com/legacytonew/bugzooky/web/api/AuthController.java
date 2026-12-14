package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.identity.application.AuthService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.security.PublicEndpoint;
import com.legacytonew.bugzooky.web.security.Logins;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * The SPA's own login (W6.S8), on the same session as the pages. A login or registration gives the session
 * a new id and the CSRF token a new value (BUG-047), and sends the new token's cookie with the answer. Every
 * write here needs the CSRF header, the login and registration included, so another site can't log someone
 * in as its own account (login CSRF). A wrong login is one message, whether the username or the password was
 * wrong, so the API doesn't tell anyone which usernames exist; the legacy page still does (BHV-003…BHV-005).
 */
@RestController
@RequestMapping(ApiPaths.BASE + "/auth")
@Tag(name = "Authentication", description = "Logging in and out, who is logged in, and registering")
class AuthController {

    static final String WRONG_LOGIN = "The username or password is wrong.";
    static final int USERNAME_MIN = 5;
    static final int USERNAME_MAX = 20;
    static final int NAME_MAX = 50;
    static final int PASSWORD_MIN = 5;
    static final int PASSWORD_MAX = 20;

    private final AuthService auth;
    private final PersonService people;
    private final Logins logins;
    private final CsrfTokenRepository tokens;

    AuthController(AuthService auth, PersonService people, Logins logins, CsrfTokenRepository tokens) {
        this.auth = auth;
        this.people = people;
        this.logins = logins;
        this.tokens = tokens;
    }

    /** Logs in: the person, or a 401 problem. Username and password are trimmed, as the login page trims them. */
    @PostMapping("/login")
    @PublicEndpoint
    PersonDto login(@RequestBody LoginInput input, HttpServletRequest request, HttpServletResponse response) {
        List<InvalidInputException.FieldError> errors = new ArrayList<>();
        String username = required(input.username(), "username", errors);
        String password = required(input.password(), "password", errors);
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        AuthService.LoginResult result = auth.login(username, password);
        if (!result.succeeded()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, WRONG_LOGIN);
        }
        logIn(result.person(), request, response);
        return PersonDto.of(result.person());
    }

    /** Logs out, if anyone is logged in: the session ends and the CSRF token gets a new value. */
    @PostMapping("/logout")
    @PublicEndpoint
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate(); // with it the login (Spring Security keeps it in the session)
        }
        SecurityContextHolder.clearContext();
        tokens.saveToken(tokens.generateToken(request), request, response);
    }

    /** Who is logged in; anyone else gets a 401 problem, as on every resource that needs a login. */
    @GetMapping("/me")
    PersonDto me() {
        return Logins.current().map(people::asStored).map(PersonDto::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No one is logged in."));
    }

    /**
     * Registers and logs in: 201, the person's address, and the person. The registration pages' rules: a
     * username of 5 to 20 nobody has (ignoring case), first and last names of at most 50, a password of 5 to
     * 20 and a confirmation that matches it, all trimmed (BHV-009 to BHV-011).
     */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED) // ResponseEntity.created answers it; this tells the contract
    @PublicEndpoint
    ResponseEntity<PersonDto> register(@RequestBody RegistrationInput input, HttpServletRequest request,
            HttpServletResponse response) {
        List<InvalidInputException.FieldError> errors = new ArrayList<>();
        String username = text(input.username(), "username", USERNAME_MIN, USERNAME_MAX, errors);
        String firstName = text(input.firstName(), "firstName", 1, NAME_MAX, errors);
        String lastName = text(input.lastName(), "lastName", 1, NAME_MAX, errors);
        String password = text(input.password(), "password", PASSWORD_MIN, PASSWORD_MAX, errors);
        String confirm = text(input.confirmPassword(), "confirmPassword", PASSWORD_MIN, PASSWORD_MAX, errors);
        Set<AuthService.RegistrationProblem> problems = username == null ? Set.of()
                : auth.registrationProblems(username, password, confirm);
        if (problems.contains(AuthService.RegistrationProblem.USERNAME_TAKEN)) {
            // Checked only for a valid username, which has no other error: first, as username is the first field.
            errors.add(0, new InvalidInputException.FieldError("username", "is already taken: " + username));
        }
        if (password != null && confirm != null && problems.contains(AuthService.RegistrationProblem.PASSWORDS_DIFFER)) {
            errors.add(new InvalidInputException.FieldError("confirmPassword", "doesn't match the password"));
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        Person person = auth.register(new Person(username, password, firstName, lastName, null));
        logIn(person, request, response);
        return ResponseEntity.created(URI.create(request.getContextPath() + ApiPaths.BASE + "/people/" + person.getId()))
                .body(PersonDto.of(person));
    }

    /**
     * Checks registration's first step on its own (W8.S7): 204 when the names pass and nobody has the
     * username, else 400 with each field's problem, in {@code register}'s words. The app asks this before it
     * asks for a password, as the pages' first step did (BHV-010). Nothing is saved; passwords are ignored.
     */
    @PostMapping("/register/check")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PublicEndpoint
    void checkRegistration(@RequestBody RegistrationInput input) {
        List<InvalidInputException.FieldError> errors = new ArrayList<>();
        String username = text(input.username(), "username", USERNAME_MIN, USERNAME_MAX, errors);
        text(input.firstName(), "firstName", 1, NAME_MAX, errors);
        text(input.lastName(), "lastName", 1, NAME_MAX, errors);
        if (username != null && auth.registrationProblems(username, null, null)
                .contains(AuthService.RegistrationProblem.USERNAME_TAKEN)) {
            errors.add(0, new InvalidInputException.FieldError("username", "is already taken: " + username));
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
    }

    /** Logs the person in, and makes the new CSRF token now, so its cookie goes with this answer. */
    private void logIn(Person person, HttpServletRequest request, HttpServletResponse response) {
        logins.logIn(person, request, response);
        if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
            token.getToken();
        }
    }

    private static String required(String value, String field, List<InvalidInputException.FieldError> errors) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            errors.add(new InvalidInputException.FieldError(field, "is required"));
            return null;
        }
        return trimmed;
    }

    private static String text(String value, String field, int min, int max, List<InvalidInputException.FieldError> errors) {
        String trimmed = required(value, field, errors);
        if (trimmed != null && (trimmed.length() < min || trimmed.length() > max)) {
            errors.add(new InvalidInputException.FieldError(field,
                    "must be from " + min + " to " + max + " characters, not " + trimmed.length()));
            return null;
        }
        return trimmed;
    }
}
