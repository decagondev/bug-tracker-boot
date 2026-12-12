package com.legacytonew.bugzooky.web.mvc.bugs;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.ConcurrentEditException;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.web.mvc.BadRequestPage;
import com.legacytonew.bugzooky.web.mvc.LegacyDates;
import com.legacytonew.bugzooky.web.mvc.LegacyEvents;
import com.legacytonew.bugzooky.web.mvc.LegacyForms;
import com.legacytonew.bugzooky.web.mvc.convert.EntityIdConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.convert.ConversionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.util.HtmlUtils;

/**
 * The single bug form and its save (BHV-020…BHV-029), replacing {@code AddEditBug.jsp} (W3.S5) and
 * {@code SingleBugActionBean} (W3.S6). The form posts to its own address; a save with errors shows the
 * form again with what was typed and the errors, and a good one goes to the bug list, or back to the
 * bug for "Save and Add Another" (BHV-027).
 *
 * <p>Changes from the original: the add form selects status New (DEV-014, BUG-022); a bad id names the
 * value typed (DEV-016, BUG-027); only the id is read from the address or from a post naming no button,
 * so opening the form never changes a bug (DEV-023, BUG-035); stored text is printed as text,
 * attachments included (DEV-019, BUG-036); a rejected save changes nothing (DEV-013, BUG-023); a deleted
 * component or owner stays selected and saved (DEV-015, BUG-024); a post can change only the form's
 * fields (BUG-038); a post that names two buttons is refused like other crafted posts (DEV-010).
 */
@Controller
public class SingleBugController {

    /** Where the form posts (DEV-011, W4.S6); it was {@code /bugzooky/SingleBug.action}. */
    public static final String PATH = "/bugs/form";

    /** DEV-036 (W5.S5): the message when someone else saved the bug after the form was opened. */
    public static final String CONFLICT = "This bug was saved by someone else after you opened it, so your changes "
            + "were not saved. The form shows what you typed: save again to replace the other changes with yours.";
    /** The add form. */
    public static final String NEW = "/bugs/new";
    /** The edit form for a bug; any text may be its id, and one that isn't a bug's is refused as before. */
    public static final String EDIT = "/bugs/{id}";
    static final String BUG = "bug";
    /** The legacy bean's events: its default {@code view}, and the two buttons. */
    private static final List<String> EVENTS = List.of("view", "save", "saveAndAgain");

    private final BugService bugs;
    private final ComponentService components;
    private final PersonService people;
    private final LegacyForms forms;
    private final LegacyDates dates;
    private final EntityIdConverter<Bug> bugIds;
    private final BugSave save;

    public SingleBugController(BugService bugs, ComponentService components, PersonService people,
            LegacyForms forms, LegacyDates dates, @Qualifier("mvcConversionService") ConversionService conversions,
            @Qualifier("mvcValidator") org.springframework.validation.Validator validator) {
        this.bugs = bugs;
        this.components = components;
        this.people = people;
        this.forms = forms;
        this.dates = dates;
        this.bugIds = new EntityIdConverter<>("Bug", bugs::find, Bug::getId);
        this.save = new BugSave(conversions, bugIds, components, people, validator);
    }

    /** The add form; nothing in the address is read. */
    @GetMapping({NEW, PATH})
    public String open(Model model) {
        return open(null, model);
    }

    /** The edit form for the bug the address names; an unknown id is the add form (BHV-022). */
    @GetMapping(EDIT)
    public String open(@PathVariable("id") String typed, Model model) {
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
     * "Save and Return", "Save and Add Another", or a post naming neither, which shows the form as the
     * legacy default handler did. A post no page could send gets 400 (DEV-010): no Stripes-written
     * {@code _sourcePage}, two buttons, or an event the form doesn't have.
     */
    @PostMapping(PATH)
    public ModelAndView post(HttpServletRequest request, HttpServletResponse response, Model model) throws IOException {
        String event = LegacyEvents.chosen(request, EVENTS);
        if (!forms.sentFromAPage(request) || event == null) {
            BadRequestPage.write(response, BadRequestPage.NOT_FROM_A_PAGE);
            return null;
        }
        if ("view".equals(event)) {
            return new ModelAndView(open(request.getParameter(BUG), model));
        }
        BugSave.Result result = save.read(request.getParameterMap());
        Attachment attachment = forms.upload(request, "newAttachment").map(SingleBugController::attachment).orElse(null);
        if (!result.errors().isEmpty()) {
            return new ModelAndView(show(model, result.preview(), List.copyOf(result.errors().values()),
                    result.errors().keySet(), BugFormPage.firstValues(request)));
        }
        Bug bug = result.bug() != null ? result.bug() : new Bug();
        Bug saved;
        try {
            Integer opened = version(request.getParameter(VERSION));
            bugs.checkUnchanged(result.bug(), opened);
            result.form().applyTo(bug);
            saved = bugs.save(bug, attachment);
        } catch (ConcurrentEditException e) {
            // DEV-036: shown again with what was typed and the current version, so saving again is a choice.
            Map<String, String> typed = new java.util.HashMap<>(BugFormPage.firstValues(request));
            typed.put(VERSION, String.valueOf(bugs.find(e.bugId()).orElseThrow().getVersion()));
            return new ModelAndView(show(model, result.preview(), List.of(CONFLICT), Set.of(), typed));
        }
        return new ModelAndView("saveAndAgain".equals(event)
                ? "redirect:/bugs/" + saved.getId()
                : "redirect:" + BugListController.PATH);
    }


    /** The version the form was opened with (DEV-036); none if it sent none, or none a number. */
    static Integer version(String posted) {
        try {
            return posted == null ? null : Integer.valueOf(posted.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** The form's hidden field naming the version it shows (DEV-036). */
    static final String VERSION = "bug.version";

    private static Attachment attachment(LegacyForms.Upload upload) {
        Attachment attachment = new Attachment();
        attachment.setName(upload.fileName());
        attachment.setSize(upload.data().length);
        attachment.setContentType(upload.contentType());
        attachment.setData(upload.data());
        return attachment;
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
