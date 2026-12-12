package com.legacytonew.bugzooky.web.mvc.admin;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.mvc.BadRequestPage;
import com.legacytonew.bugzooky.web.mvc.LegacyEvents;
import com.legacytonew.bugzooky.web.mvc.LegacyForms;
import com.legacytonew.bugzooky.web.mvc.convert.EntityIdConverter;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * The admin page (BHV-037…BHV-042), shown at both of the legacy beans' addresses, and both forms' saves,
 * replacing {@code AdministerComponentsActionBean} (W3.S9), {@code AdministerPeopleActionBean} and
 * {@code AdministerBugzooky.jsp} (W3.S10).
 *
 * <p>Changes from the original: the page reads nothing from its address or from a post naming no button,
 * so a link renames no one (BUG-043) and saves nothing (DEV-023, BUG-035); a rejected save renames nothing
 * (DEV-013, BUG-023); only the page's fields can be set (BUG-038); each form shows only its own ticks and
 * errors (DEV-028, BUG-042); with no components, or no people, the new row can be saved (DEV-027, BUG-041); a
 * new person needs a password (DEV-009, BUG-009); a new row a failed save kept can be saved once corrected
 * (DEV-029, BUG-045); a post no page could send is refused with 400 (DEV-010), as is one naming both of the
 * components form's buttons, which was a 500.
 */
@Controller
public class AdministerController {

    public static final String COMPONENTS = "/admin/components"; // were AdministerComponents.action and
    public static final String PEOPLE = "/admin/people"; // AdministerPeople.action (DEV-011, W4.S6)
    /** The legacy components bean's events: its default {@code view}, and "Save Changes". */
    private static final List<String> EVENTS = List.of("view", "save");
    /** The legacy people bean's events: its default {@code view}, and "Save Changes" (named "Save"). */
    private static final List<String> PEOPLE_EVENTS = List.of("view", "Save");

    private final ComponentService components;
    private final PersonService people;
    private final LegacyForms forms;
    private final ComponentSave save;
    private final PeopleSave peopleSave;

    public AdministerController(ComponentService components, PersonService people, LegacyForms forms) {
        this.components = components;
        this.people = people;
        this.forms = forms;
        this.save = new ComponentSave(new EntityIdConverter<>("Component", components::find, Component::getId));
        this.peopleSave = new PeopleSave(new EntityIdConverter<>("Person", people::find, Person::getId), people::findAll);
    }

    /** The page as stored; nothing in the address is read (BUG-043, DEV-023). */
    @GetMapping({COMPONENTS, PEOPLE})
    public String open(Model model) {
        return show(model, AdminPage.of(people.findAll(), components.findAll()), List.of(), List.of());
    }

    /**
     * "Save Changes" on the components form, or a post naming no button, which shows the page as the
     * legacy default handler did. A post no page could send gets 400 (DEV-010).
     */
    @PostMapping(COMPONENTS)
    public ModelAndView post(HttpServletRequest request, HttpServletResponse response, Model model) throws IOException {
        String event = LegacyEvents.chosen(request, EVENTS);
        if (!forms.sentFromAPage(request) || event == null) {
            BadRequestPage.write(response, BadRequestPage.NOT_FROM_A_PAGE);
            return null;
        }
        if ("view".equals(event)) {
            return new ModelAndView(open(model));
        }
        ComponentSave.Result result = save.read(request.getParameterMap(), RequestContextUtils.getLocale(request));
        if (!result.errors().isEmpty()) {
            return new ModelAndView(show(model, AdminPage.of(people.findAll(), result), List.of(), result.errors()));
        }
        List<Component> changed = new ArrayList<>();
        for (ComponentSave.Row row : result.rows()) {
            Component component = row.component() != null ? row.component() : new Component();
            component.setName(row.name());
            changed.add(component);
        }
        components.saveAndDelete(changed, result.deleteIds());
        return new ModelAndView("redirect:" + COMPONENTS);
    }

    /**
     * "Save Changes" on the people form, or a post naming no button, which shows the page as the legacy
     * default handler did. A post no page could send gets 400 (DEV-010). The stored people are changed in
     * place and saved, as Stripes changed them, so renaming the logged-in user renames them in the header too.
     */
    @PostMapping(PEOPLE)
    public ModelAndView people(HttpServletRequest request, HttpServletResponse response, Model model) throws IOException {
        String event = LegacyEvents.chosen(request, PEOPLE_EVENTS);
        if (!forms.sentFromAPage(request) || event == null) {
            BadRequestPage.write(response, BadRequestPage.NOT_FROM_A_PAGE);
            return null;
        }
        if ("view".equals(event)) {
            return new ModelAndView(open(model));
        }
        PeopleSave.Result result = peopleSave.read(request.getParameterMap(), RequestContextUtils.getLocale(request));
        if (!result.errors().isEmpty()) {
            return new ModelAndView(show(model, AdminPage.of(result, components.findAll()), result.errors(), List.of()));
        }
        List<Person> changed = new ArrayList<>();
        for (PeopleSave.Row row : result.rows()) {
            Person person = row.isNew() ? new Person() : row.person();
            row.applyTo(person);
            changed.add(person);
        }
        people.saveAndDelete(changed, result.deleteIds());
        return new ModelAndView("redirect:" + PEOPLE);
    }

    private String show(Model model, AdminPage page, List<String> peopleErrors, List<String> componentErrors) {
        model.addAttribute("page", page);
        model.addAttribute("peopleErrors", peopleErrors);
        model.addAttribute("errors", componentErrors);
        model.addAttribute("peopleSourcePageField", forms.sourcePage(PEOPLE));
        model.addAttribute("sourcePageField", forms.sourcePage(COMPONENTS));
        boolean anyPeople = !page.getPeople().isEmpty();
        model.addAttribute("peopleFieldsPresent", forms.fieldsPresent(anyPeople ? List.of("deleteIds") : List.of()));
        model.addAttribute("componentFieldsPresent",
                forms.fieldsPresent(page.getComponents().isEmpty() ? List.of() : List.of("deleteIds")));
        return "bugzooky/administer";
    }
}
