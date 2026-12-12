package com.legacytonew.bugzooky.web.mvc.login;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import com.legacytonew.bugzooky.identity.application.AuthService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.mvc.BadRequestPage;
import com.legacytonew.bugzooky.web.mvc.LegacyEvents;
import com.legacytonew.bugzooky.web.mvc.LegacyForms;
import com.legacytonew.bugzooky.web.mvc.PublicEndpoint;
import com.legacytonew.bugzooky.web.security.Logins;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.util.HtmlUtils;

/**
 * Login and logout (BHV-001…BHV-008), the Spring MVC twin of {@code LoginActionBean}, {@code LogoutActionBean},
 * {@code Login.jsp} and {@code Exit.jsp}, which W3.S11 retired. Both addresses answer GET and POST, as Stripes'
 * did, but only a post logs in: a link shows the login page (BUG-046, W4.S5). A post must come from a page,
 * with its CSRF token, and a login gets a new session id ({@link Logins}, BUG-047). The addresses on the pages are
 * built from the context path (BUG-004), and nothing logs the Stripes form tag's errors any more (BUG-006).
 */
@Controller
@PublicEndpoint
public class LoginController {

    public static final String LOGIN = "/login"; // were Login.action and Logout.action (DEV-011, W4.S6)
    public static final String LOGOUT = "/logout";
    /** Where a login goes when it wasn't sent from a page that needed one. */
    static final String BUG_LIST = com.legacytonew.bugzooky.web.mvc.bugs.BugListController.PATH;
    private static final List<String> EVENTS = List.of("view", "login");
    static final String PASSWORD_REQUIRED = "Password is a required field";
    static final String USERNAME_REQUIRED = "Username is a required field";
    static final String WRONG_PASSWORD = "The Password entered does not match the Password on file.";

    private final AuthService auth;
    private final LegacyForms forms;
    private final Logins logins;
    private final PersonService people;
    private final Random ids = new Random();

    public LoginController(AuthService auth, LegacyForms forms, Logins logins, PersonService people) {
        this.auth = auth;
        this.forms = forms;
        this.logins = logins;
        this.people = people;
    }

    /** Stripes' message for a username nobody has, with the name as typed, escaped. */
    static String unknownUser(String typed) {
        return "The Username '" + HtmlUtils.htmlEscape(typed) + "' does not exist. Please check your Username and try again.";
    }

    @RequestMapping(value = LOGIN, method = {RequestMethod.GET, RequestMethod.POST})
    public String login(HttpServletRequest request, HttpServletResponse response, Model model) throws IOException {
        String event = LegacyEvents.chosen(request, EVENTS);
        if (event == null || "POST".equals(request.getMethod()) && !forms.sentFromAPage(request)) {
            BadRequestPage.write(response, BadRequestPage.NOT_FROM_A_PAGE);
            return null;
        }
        if ("view".equals(event) || !"POST".equals(request.getMethod())) {
            return show(request, model, List.of()); // a link names the event but logs no one in (BUG-046)
        }
        String username = trimmed(request.getParameter("username"));
        String password = trimmed(request.getParameter("password"));
        List<String> errors = new ArrayList<>();
        if (password == null) {
            errors.add(PASSWORD_REQUIRED);
        }
        if (username == null) {
            errors.add(USERNAME_REQUIRED);
        }
        if (!errors.isEmpty()) {
            return show(request, model, errors);
        }
        AuthService.LoginResult result = auth.login(username, password);
        switch (result.outcome()) {
        case UNKNOWN_USERNAME:
            return show(request, model, List.of(unknownUser(request.getParameter("username"))));
        case WRONG_PASSWORD:
            return show(request, model, List.of(WRONG_PASSWORD));
        default:
            logins.logIn(result.person(), request, response);
            String target = trimmed(request.getParameter("targetUrl"));
            // DEV-004 (W4.S5): only a path in this app; anything else goes to the bug list. The original
            // put the context path in front of anything, which kept it on this site but made broken addresses.
            String location = request.getContextPath() + (isPathInThisApp(target) ? target : BUG_LIST);
            response.sendRedirect(response.encodeRedirectURL(location));
            return null;
        }
    }

    /** A path from the context root: "/" then neither "/" nor "\\" (another host), and no control characters. */
    static boolean isPathInThisApp(String target) {
        return target != null && target.startsWith("/") && !target.startsWith("//") && !target.contains("\\")
                && target.chars().noneMatch(Character::isISOControl);
    }

    @RequestMapping(value = LOGOUT, method = {RequestMethod.GET, RequestMethod.POST})
    public String logout(HttpServletRequest request, HttpServletResponse response, Model model) {
        // A post not sent from a page is refused before this, without its CSRF token (DEV-005, W4.S5).
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate(); // with it the login (Spring Security keeps it in the session)
        }
        SecurityContextHolder.clearContext();
        model.addAttribute("loggedInUser", null); // read before the handler ran (LayoutModel)
        request.getSession(); // the exit page starts a new session, as the JSP did
        return "bugzooky/exit";
    }

    /** The login page: values as typed (first ones), else the logged-in user's name; the password never. */
    private String show(HttpServletRequest request, Model model, List<String> errors) {
        request.getSession(); // the page starts a session, as the JSP did
        String username = request.getParameter("username");
        if (username == null) {
            username = Logins.current().map(people::asStored).map(Person::getUsername).orElse(null);
        }
        String target = request.getParameter("targetUrl");
        String focusId = "stripes-" + ids.nextInt();
        model.addAttribute("errors", errors);
        model.addAttribute("username", username);
        model.addAttribute("targetUrl", target); // none writes value="", as Stripes did
        model.addAttribute("focusId", focusId);
        model.addAttribute("focusScript", "setTimeout(function(){try{var z=document.getElementById('" + focusId
                + "');z.focus();z.select();}catch(e){}},1);");
        model.addAttribute("sourcePageField", forms.sourcePage(LOGIN));
        model.addAttribute("fieldsPresentField", forms.fieldsPresent(List.of()));
        return "bugzooky/login";
    }

    private static String trimmed(String value) {
        String trimmed = value == null ? null : value.trim();
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }
}
