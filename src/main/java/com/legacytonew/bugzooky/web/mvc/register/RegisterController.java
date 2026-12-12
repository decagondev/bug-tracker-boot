package com.legacytonew.bugzooky.web.mvc.register;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import com.legacytonew.bugzooky.identity.application.AuthService;
import com.legacytonew.bugzooky.identity.application.AuthService.RegistrationProblem;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.mvc.BadRequestPage;
import com.legacytonew.bugzooky.web.mvc.LegacyEvents;
import com.legacytonew.bugzooky.web.mvc.LegacyForms;
import com.legacytonew.bugzooky.web.mvc.PublicEndpoint;
import com.legacytonew.bugzooky.web.security.Logins;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.util.HtmlUtils;

/**
 * Registration in two steps (BHV-009…BHV-013), the Spring MVC twin of {@code RegisterActionBean},
 * {@code Register.jsp} and {@code Register2.jsp}, which W3.S13 retired. The checks, messages and pages are
 * Stripes'. Step one's values wait in the session for step two (DEV-031), not in hidden fields as the
 * Stripes wizard carried them; a step two with nothing waiting (the session ended) starts again at step
 * one, and a later step one replaces what was waiting. A request naming
 * a step must come from a page, and may name one only (DEV-010: each was a 500, RISK-005).
 */
@Controller
@PublicEndpoint
public class RegisterController {

    public static final String REGISTER = "/register"; // was Register.action (DEV-011, W4.S6)
    static final String BUG_LIST = com.legacytonew.bugzooky.web.mvc.bugs.BugListController.PATH;
    /** The session attribute holding step one's values between the steps. */
    static final String STEP_ONE = RegisterController.class.getName() + ".stepOne";
    private static final List<String> EVENTS = List.of("start", "gotoStep2", "register");
    static final String PASSWORDS_DIFFER = "The Passwords entered did not match.";

    /** Step one's checked values, trimmed. */
    record StepOne(String firstName, String lastName, String username) implements Serializable {
    }

    private final AuthService auth;
    private final LegacyForms forms;
    private final Logins logins;
    private final Random ids = new Random();

    public RegisterController(AuthService auth, LegacyForms forms, Logins logins) {
        this.auth = auth;
        this.forms = forms;
        this.logins = logins;
    }

    /** Stripes' message for a username someone has, quoting it as given, escaped. */
    public static String taken(String username) {
        return "The Username '" + HtmlUtils.htmlEscape(username) + "' is already taken.";
    }

    /** The confirmation the bug list shows after registering. Plain text. */
    static String thanks(StepOne registered) {
        return "Thank you for registering, " + registered.firstName() + ". Your account has been created with username '"
                + registered.username() + "'.";
    }

    @RequestMapping(value = REGISTER, method = {RequestMethod.GET, RequestMethod.POST})
    public String register(HttpServletRequest request, HttpServletResponse response, Model model) throws IOException {
        String event = LegacyEvents.chosen(request, EVENTS);
        boolean fromAPage = forms.sentFromAPage(request);
        if (event == null || !fromAPage && ("POST".equals(request.getMethod()) || !"start".equals(event))) {
            BadRequestPage.write(response, BadRequestPage.NOT_FROM_A_PAGE);
            return null;
        }
        if ("gotoStep2".equals(event)) {
            return gotoStep2(request, model);
        }
        StepOne stepOne = waiting(request);
        if ("register".equals(event) && stepOne != null) {
            return register(request, response, model, stepOne);
        }
        // Step one stays waiting when the first page is opened again: a step-two form still open works, as
        // the wizard's did.
        return stepOnePage(request, model, Map.of(), false);
    }

    private String gotoStep2(HttpServletRequest request, Model model) {
        Map<String, String> errors = new LinkedHashMap<>();
        String firstName = checked(request, "user.firstName", "First Name", 0, 50, errors);
        String lastName = checked(request, "user.lastName", "Last Name", 0, 50, errors);
        String username = checked(request, "user.username", "Username", 5, 20, errors);
        // As Stripes: the checks across fields run only when every field passed its own.
        if (errors.isEmpty() && auth.registrationProblems(username, null, null).contains(RegistrationProblem.USERNAME_TAKEN)) {
            errors.put("user.username", taken(request.getParameter("user.username")));
        }
        if (!errors.isEmpty()) {
            return stepOnePage(request, model, errors, true);
        }
        StepOne stepOne = new StepOne(firstName, lastName, username);
        request.getSession().setAttribute(STEP_ONE, stepOne);
        return stepTwoPage(model, stepOne, List.of(), Set.of());
    }

    private String register(HttpServletRequest request, HttpServletResponse response, Model model, StepOne stepOne)
            throws IOException {
        // Stripes listed the confirmation's error before the password's.
        List<String> errors = new ArrayList<>();
        List<String> flagged = new ArrayList<>();
        String confirm = request.getParameter("confirmPassword");
        String password = request.getParameter("user.password");
        RegistrationChecks.check(confirm, "Confirm Password", 5, 20).ifPresent(e -> {
            errors.add(e);
            flagged.add("confirmPassword");
        });
        RegistrationChecks.check(password, "Password", 5, 20).ifPresent(e -> {
            errors.add(e);
            flagged.add("user.password");
        });
        if (errors.isEmpty()) {
            Set<RegistrationProblem> problems = auth.registrationProblems(stepOne.username(),
                    RegistrationChecks.trimmed(password), RegistrationChecks.trimmed(confirm));
            if (problems.contains(RegistrationProblem.PASSWORDS_DIFFER)) {
                errors.add(PASSWORDS_DIFFER);
                flagged.add("confirmPassword");
            }
            if (problems.contains(RegistrationProblem.USERNAME_TAKEN)) {
                errors.add(taken(stepOne.username())); // registered by someone else since step one
            }
        }
        if (!errors.isEmpty()) {
            return stepTwoPage(model, stepOne, errors, Set.copyOf(flagged));
        }
        Person person = auth.register(new Person(stepOne.username(), RegistrationChecks.trimmed(password),
                stepOne.firstName(), stepOne.lastName(), null));
        logins.logIn(person, request, response); // with a new session id (BUG-047, W4.S5)
        request.getSession().removeAttribute(STEP_ONE);
        String flash = forms.keepForRedirect(request, thanks(stepOne));
        response.sendRedirect(response.encodeRedirectURL(request.getContextPath() + BUG_LIST + "?" + flash));
        return null;
    }

    /** A field's value, trimmed; its error, if any, goes into {@code errors} under its name. */
    private static String checked(HttpServletRequest request, String name, String label, int min, int max,
            Map<String, String> errors) {
        String value = request.getParameter(name);
        RegistrationChecks.check(value, label, min, max).ifPresent(e -> errors.put(name, e));
        return RegistrationChecks.trimmed(value);
    }

    private static StepOne waiting(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : (StepOne) session.getAttribute(STEP_ONE);
    }

    /**
     * Step one. After a post each field the post sent shows its value, trimmed, or as sent when it has an
     * error; one it didn't send, or the page opened afresh, has no value attribute, as Stripes wrote them.
     * The focus is on the first field with an error, else the first field.
     */
    private String stepOnePage(HttpServletRequest request, Model model, Map<String, String> errors, boolean posted) {
        request.getSession(); // the page starts a session, as the JSP did
        List<Field> fields = new ArrayList<>();
        String focus = errors.isEmpty() ? "user.firstName" : errors.keySet().iterator().next();
        String focusId = "stripes-" + ids.nextInt();
        for (String[] f : new String[][] {{"user.firstName", "First Name", "50"}, {"user.lastName", "Last Name", "50"},
                {"user.username", "Username", "20"}}) {
            String sent = posted ? request.getParameter(f[0]) : null;
            String error = errors.get(f[0]);
            String value = sent == null ? null : error != null ? sent : RegistrationChecks.trimmed(sent);
            fields.add(new Field(f[0], f[1], f[2], "text", value, error, f[0].equals(focus) ? focusId : null));
        }
        model.addAttribute("fields", fields);
        model.addAttribute("focusScript", focusScript(focusId));
        model.addAttribute("sourcePageField", forms.sourcePage(REGISTER));
        model.addAttribute("fieldsPresentField", forms.fieldsPresent(List.of("user.firstName", "user.lastName", "user.username")));
        return "bugzooky/register";
    }

    /** Step two: the passwords are never shown back; the focus is on the first field flagged, else the password. */
    private String stepTwoPage(Model model, StepOne stepOne, List<String> errors, Set<String> flagged) {
        String focus = flagged.contains("user.password") || !flagged.contains("confirmPassword") ? "user.password" : "confirmPassword";
        String focusId = "stripes-" + ids.nextInt();
        List<Field> fields = new ArrayList<>();
        for (String[] f : new String[][] {{"user.password", "Password"}, {"confirmPassword", "Confirm Password"}}) {
            fields.add(new Field(f[0], f[1], "20", "password", null, flagged.contains(f[0]) ? "" : null,
                    f[0].equals(focus) ? focusId : null));
        }
        model.addAttribute("firstName", stepOne.firstName());
        model.addAttribute("errors", errors);
        model.addAttribute("fields", fields);
        model.addAttribute("focusScript", focusScript(focusId));
        model.addAttribute("sourcePageField", forms.sourcePage(REGISTER));
        model.addAttribute("fieldsPresentField", forms.fieldsPresent(List.of("user.password", "confirmPassword")));
        return "bugzooky/register2";
    }

    private static String focusScript(String focusId) {
        return "setTimeout(function(){try{var z=document.getElementById('" + focusId + "');z.focus();z.select();}catch(e){}},1);";
    }

    /**
     * One input row: its error is shown beside it on step one (HTML, escaped where it quotes a value);
     * on step two an error only flags the field, the list above names it.
     */
    public record Field(String name, String label, String maxlength, String type, String value, String error, String id) {

        public boolean flagged() {
            return error != null;
        }
    }
}
