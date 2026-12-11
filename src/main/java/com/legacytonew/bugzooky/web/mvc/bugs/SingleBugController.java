package com.legacytonew.bugzooky.web.mvc.bugs;

import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.servlet.DispatcherType;
import javax.servlet.http.HttpServletRequest;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.web.mvc.LegacyDates;
import com.legacytonew.bugzooky.web.mvc.LegacyForms;
import com.legacytonew.bugzooky.web.mvc.convert.EntityIdConverter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

/**
 * The single bug form (BHV-020…BHV-022), replacing {@code AddEditBug.jsp} and the view half of
 * {@code SingleBugActionBean} (W3.S5). Saving stays with Stripes until W3.S6: the form posts to the same
 * address, and Spring hands that POST on; when the save fails, Stripes forwards it back here with its
 * errors and the bug it bound (BHV-029).
 *
 * <p>Changes from the original: the add form selects status New (DEV-014, BUG-022); a bad id names the
 * value typed (DEV-016, BUG-027); fields in the address are ignored, so opening the form never changes
 * a bug (DEV-023, BUG-035); stored text is printed as text, attachments included (DEV-019, BUG-036).
 */
@Controller
public class SingleBugController {

    public static final String PATH = "/bugzooky/SingleBug.action";
    static final String BUG = "bug";

    private final BugService bugs;
    private final ComponentService components;
    private final PersonService people;
    private final LegacyForms forms;
    private final LegacyDates dates;
    private final EntityIdConverter<Bug> bugIds;

    public SingleBugController(BugService bugs, ComponentService components, PersonService people,
            LegacyForms forms, LegacyDates dates) {
        this.bugs = bugs;
        this.components = components;
        this.people = people;
        this.forms = forms;
        this.dates = dates;
        this.bugIds = new EntityIdConverter<>("Bug", bugs::find, Bug::getId);
    }

    /** The add form, or the edit form for {@code ?bug=<id>}; an unknown id is the add form (BHV-022). */
    @GetMapping(PATH)
    public String open(HttpServletRequest request, Model model) {
        String typed = request.getParameter(BUG);
        Bug bug = null;
        List<String> errors = List.of();
        Set<String> fieldsInError = Set.of();
        try {
            bug = typed == null ? null : bugIds.convert(typed);
        } catch (IllegalArgumentException e) {
            errors = List.of(HtmlUtils.htmlEscape(e.getMessage()));
            fieldsInError = Set.of(BUG);
        }
        // Only the id is read from the address (DEV-023): the original bound every field it named.
        Map<String, String> typedValues = typed == null ? Map.of() : Map.of(BUG, typed);
        return show(model, bug, errors, fieldsInError, typedValues);
    }

    /**
     * A POST from the browser is a save, which Stripes still handles: 404 tells Stripes'
     * DynamicMappingFilter to pass it on. A POST forwarded by Stripes is a failed save to show again.
     */
    @PostMapping(PATH)
    public String forwarded(HttpServletRequest request, Model model) {
        if (request.getDispatcherType() != DispatcherType.FORWARD) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        Bug bug = forms.boundValue(request, BUG, Bug.class).orElse(null);
        return show(model, bug, forms.errors(request), forms.fieldsInError(request), BugFormPage.firstValues(request));
    }

    private String show(Model model, Bug bug, List<String> errors, Set<String> fieldsInError, Map<String, String> typed) {
        BugFormPage page = new BugFormPage.Builder(bug, fieldsInError, typed, dates)
                .components(components.findAll())
                .people(people.findAll())
                .build();
        model.addAttribute("page", page);
        model.addAttribute("errors", errors);
        model.addAttribute("sourcePageField", forms.sourcePage(PATH));
        model.addAttribute("fieldsPresentField", forms.fieldsPresent(BugFormPage.SELECTS));
        return "bugzooky/bug-form";
    }
}
