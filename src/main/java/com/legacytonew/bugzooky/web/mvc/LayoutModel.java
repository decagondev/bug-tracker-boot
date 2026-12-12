package com.legacytonew.bugzooky.web.mvc;

import jakarta.servlet.http.HttpServletRequest;

import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.security.Logins;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * What every page's layout reads besides its own model: the context path, for the stylesheet and script
 * addresses, which the JSP wrote without a new session's id (W3.S13). Thymeleaf 3.0 let the layout read it
 * from {@code #request}; 3.1, with Spring Boot 3 (W4.S3), no longer offers the request to templates. And the
 * logged-in person, for the welcome line, whom the pages read from the session's {@code user} attribute
 * until Spring Security kept the login (W4.S5).
 */
@ControllerAdvice
public class LayoutModel {

    private final PersonService people;

    LayoutModel(PersonService people) {
        this.people = people;
    }

    @ModelAttribute("contextPath")
    public String contextPath(HttpServletRequest request) {
        return request.getContextPath();
    }

    @ModelAttribute("loggedInUser")
    public Person loggedInUser() {
        return Logins.current().map(people::asStored).orElse(null); // as stored now (W5.S1)
    }
}
