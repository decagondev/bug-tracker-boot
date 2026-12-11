package com.legacytonew.bugzooky.web.mvc.bugs;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.web.mvc.BadRequestPage;
import com.legacytonew.bugzooky.web.mvc.LegacyDates;
import com.legacytonew.bugzooky.web.mvc.LegacyForms;
import com.legacytonew.bugzooky.web.mvc.convert.EntityIdConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.convert.ConversionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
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

    public static final String PATH = "/bugzooky/SingleBug.action";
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
            LegacyForms forms, LegacyDates dates, @Qualifier("mvcConversionService") ConversionService conversions) {
        this.bugs = bugs;
        this.components = components;
        this.people = people;
        this.forms = forms;
        this.dates = dates;
        this.bugIds = new EntityIdConverter<>("Bug", bugs::find, Bug::getId);
        this.save = new BugSave(conversions, bugIds, components, people);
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
     * "Save and Return", "Save and Add Another", or a post naming neither, which shows the form as the
     * legacy default handler did. A post no page could send gets 400 (DEV-010): no Stripes-written
     * {@code _sourcePage}, two buttons, or an event the form doesn't have.
     */
    @PostMapping(PATH)
    public ModelAndView post(HttpServletRequest request, HttpServletResponse response, Model model) throws IOException {
        String event = event(request);
        if (!forms.sentFromAPage(request) || event == null || !EVENTS.contains(event)) {
            BadRequestPage.writeBeneathWrappers(response, BadRequestPage.NOT_FROM_A_PAGE);
            return null;
        }
        if ("view".equals(event)) {
            return new ModelAndView(open(request, model));
        }
        BugSave.Result result = save.read(request.getParameterMap());
        Attachment attachment = forms.upload(request, "newAttachment").map(SingleBugController::attachment).orElse(null);
        if (!result.errors().isEmpty()) {
            return new ModelAndView(show(model, result.preview(), List.copyOf(result.errors().values()),
                    result.errors().keySet(), BugFormPage.firstValues(request)));
        }
        Bug bug = result.bug() != null ? result.bug() : new Bug();
        result.form().applyTo(bug);
        Bug saved = bugs.save(bug, attachment);
        return new ModelAndView("saveAndAgain".equals(event)
                ? "redirect:" + PATH + "?bug=" + saved.getId()
                : "redirect:" + BugListController.PATH);
    }

    /**
     * The event, as Stripes chose it: {@code _eventName}, else the one button named (an image button
     * sends {@code name.x}), else the default; null for two.
     */
    private static String event(HttpServletRequest request) {
        String named = request.getParameter("_eventName");
        if (named != null) {
            return named;
        }
        List<String> sent = EVENTS.stream()
                .filter(e -> request.getParameter(e) != null || request.getParameter(e + ".x") != null)
                .collect(java.util.stream.Collectors.toList());
        return sent.isEmpty() ? "view" : sent.size() == 1 ? sent.get(0) : null;
    }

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
