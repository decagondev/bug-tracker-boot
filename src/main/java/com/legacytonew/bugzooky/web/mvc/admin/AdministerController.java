package com.legacytonew.bugzooky.web.mvc.admin;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.web.mvc.BadRequestPage;
import com.legacytonew.bugzooky.web.mvc.LegacyEvents;
import com.legacytonew.bugzooky.web.mvc.LegacyForms;
import com.legacytonew.bugzooky.web.mvc.convert.EntityIdConverter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * The admin page (BHV-037…BHV-042), shown at both of the legacy beans' addresses, and the components
 * form's save, replacing {@code AdministerComponentsActionBean} (W3.S9). The people form still posts to
 * {@code AdministerPeopleActionBean} until W3.S10: a POST there gets a 404 from Spring, so Stripes'
 * {@code DynamicMappingFilter} runs the Stripes save, and a failed one shows {@code AdministerBugzooky.jsp}
 * as before. The page carries that JSP as both forms' source page and in "View this JSP".
 *
 * <p>Changes from the original: the page reads nothing from its address or from a post naming no button,
 * so a link renames no one (BUG-043) and saves nothing (DEV-023, BUG-035); a rejected save renames nothing
 * (DEV-013, BUG-023); only names can be set (BUG-038); each form shows only its own ticks and errors
 * (DEV-028, BUG-042); with no components the new row can be saved (DEV-027, BUG-041); a post no page could
 * send is refused with 400 (DEV-010), as is one naming both buttons, which was a 500.
 */
@Controller
public class AdministerController {

    public static final String COMPONENTS = "/bugzooky/AdministerComponents.action";
    public static final String PEOPLE = "/bugzooky/AdministerPeople.action";
    /** The JSP that still shows the people form's errors, until W3.S10. */
    static final String JSP = "/bugzooky/AdministerBugzooky.jsp";
    /** The legacy components bean's events: its default {@code view}, and "Save Changes". */
    private static final List<String> EVENTS = List.of("view", "save");

    private final ComponentService components;
    private final PersonService people;
    private final LegacyForms forms;
    private final ComponentSave save;

    public AdministerController(ComponentService components, PersonService people, LegacyForms forms) {
        this.components = components;
        this.people = people;
        this.forms = forms;
        this.save = new ComponentSave(new EntityIdConverter<>("Component", components::find, Component::getId));
    }

    /** The page as stored; nothing in the address is read (BUG-043, DEV-023). */
    @GetMapping({COMPONENTS, PEOPLE})
    public String open(Model model) {
        return show(model, AdminPage.of(people.findAll(), components.findAll()), List.of());
    }

    /**
     * "Save Changes" on the components form, or a post naming no button, which shows the page as the
     * legacy default handler did. A post no page could send gets 400 (DEV-010).
     */
    @PostMapping(COMPONENTS)
    public ModelAndView post(HttpServletRequest request, HttpServletResponse response, Model model) throws IOException {
        String event = LegacyEvents.chosen(request, EVENTS);
        if (!forms.sentFromAPage(request) || event == null) {
            BadRequestPage.writeBeneathWrappers(response, BadRequestPage.NOT_FROM_A_PAGE);
            return null;
        }
        if ("view".equals(event)) {
            return new ModelAndView(open(model));
        }
        ComponentSave.Result result = save.read(request.getParameterMap(), RequestContextUtils.getLocale(request));
        if (!result.errors().isEmpty()) {
            return new ModelAndView(show(model, AdminPage.of(people.findAll(), result), result.errors()));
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

    /** The people form's save is still Stripes': 404 tells Stripes' {@code DynamicMappingFilter} to run it. */
    @PostMapping(PEOPLE)
    public void people() {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private String show(Model model, AdminPage page, List<String> errors) {
        model.addAttribute("page", page);
        model.addAttribute("errors", errors);
        model.addAttribute("sourcePageField", forms.sourcePage(JSP));
        boolean anyPeople = !page.getPeople().isEmpty();
        model.addAttribute("peopleFieldsPresent", forms.fieldsPresent(anyPeople ? List.of("deleteIds") : List.of()));
        model.addAttribute("componentFieldsPresent",
                forms.fieldsPresent(page.getComponents().isEmpty() ? List.of() : List.of("deleteIds")));
        return "bugzooky/administer";
    }
}
