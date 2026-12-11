package com.legacytonew.bugzooky.web.mvc.bugs;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.web.mvc.BadRequestPage;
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
 * Bulk add and edit (BHV-019, BHV-033…BHV-036), replacing {@code MultiBugActionBean} and
 * {@code BulkAddEditBugs.jsp} (W3.S8). "Bulk Edit" on the list posts the ticked bugs here; with none, the
 * list comes back with an error. The page's form posts here too: a save with errors shows the rows again
 * with the errors, and a good one goes to the bug list.
 *
 * <p>Changes from the original: only the bugs' ids are read from the address or from a post naming no
 * button, and a GET never saves, so a link changes no bug (DEV-023, BUG-035); a rejected save changes
 * nothing (DEV-013, BUG-023); a post can change only the page's five fields (BUG-038); a deleted component
 * or owner stays selected and saved (DEV-015, BUG-024); a blank row above a filled one is skipped
 * (DEV-025, BUG-040); errors within a column are in a fixed order (DEV-026); a post no page could send is
 * refused with 400 (DEV-010), as is one naming both buttons, which was a 500.
 */
@Controller
public class MultiBugController {

    public static final String PATH = "/bugzooky/MultiBug.action";
    static final String NONE_SELECTED = "You must select at least one bug to edit.";
    /** The legacy bean's events: its default {@code view} (the list's "Bulk Edit"), and the page's "Save". */
    private static final List<String> EVENTS = List.of("view", "save");
    private static final Pattern ROW_ID = Pattern.compile("bugs\\[(\\d{1,9})\\]");

    private final BugService bugs;
    private final ComponentService components;
    private final PersonService people;
    private final LegacyForms forms;
    private final BugListController list;
    private final EntityIdConverter<Bug> bugIds;
    private final BulkSave save;

    public MultiBugController(BugService bugs, ComponentService components, PersonService people, LegacyForms forms,
            BugListController list, @Qualifier("mvcConversionService") ConversionService conversions) {
        this.bugs = bugs;
        this.components = components;
        this.people = people;
        this.forms = forms;
        this.list = list;
        this.bugIds = new EntityIdConverter<>("Bug", bugs::find, Bug::getId);
        this.save = new BulkSave(conversions, bugIds, components, people);
    }

    /** Bulk Add, or the rows for the bugs the address names; nothing else in it is read (DEV-023). */
    @GetMapping(PATH)
    public String open(HttpServletRequest request, Model model) {
        return view(request, model);
    }

    /**
     * "Bulk Edit" from the list, "Save", or a post naming neither, which shows the page as the legacy
     * default handler did. A post no page could send gets 400 (DEV-010): no Stripes-written
     * {@code _sourcePage}, two buttons, or an event the page doesn't have.
     */
    @PostMapping(PATH)
    public ModelAndView post(HttpServletRequest request, HttpServletResponse response, Model model) throws IOException {
        String event = event(request);
        if (!forms.sentFromAPage(request) || event == null || !EVENTS.contains(event)) {
            BadRequestPage.writeBeneathWrappers(response, BadRequestPage.NOT_FROM_A_PAGE);
            return null;
        }
        if ("view".equals(event)) {
            return new ModelAndView(view(request, model));
        }
        BulkSave.Result result = save.read(request.getParameterMap());
        if (!result.errors().isEmpty()) {
            return new ModelAndView(show(model, BulkPage.of(result, components.findAll(), people.findAll()), result.errors()));
        }
        List<Bug> changed = new ArrayList<>();
        for (BulkSave.Row row : result.rows()) {
            Bug bug = row.bug() != null ? row.bug() : new Bug();
            row.applyTo(bug);
            changed.add(bug);
        }
        bugs.saveAll(changed);
        return new ModelAndView("redirect:" + BugListController.PATH);
    }

    /**
     * The legacy {@code view} handler. Ids that find no bug are left out; one that isn't a number is an
     * error, and then no bug is shown, as Stripes bound none. From the list's button ({@code view} named)
     * with no bug, the list comes back with the error (BHV-019).
     */
    private String view(HttpServletRequest request, Model model) {
        Set<String> errors = new LinkedHashSet<>();
        List<Bug> found = new ArrayList<>();
        for (String typed : ids(request)) {
            String id = typed.trim();
            if (id.isEmpty()) {
                continue;
            }
            try {
                Bug bug = bugIds.convert(id);
                if (bug != null) {
                    found.add(bug);
                }
            } catch (IllegalArgumentException e) {
                errors.add(HtmlUtils.htmlEscape(e.getMessage()));
            }
        }
        if (!errors.isEmpty()) {
            found.clear();
        }
        if (request.getParameter("view") != null && found.isEmpty()) {
            List<String> all = new ArrayList<>();
            all.add(NONE_SELECTED);
            all.addAll(errors);
            return list.show(request, model, all, errors.size() > 0);
        }
        return show(model, BulkPage.of(found, components.findAll(), people.findAll()), List.copyOf(errors));
    }

    /** The ids a request names: the list's ticked {@code bugs}, then the page's own {@code bugs[n]} by row. */
    private static List<String> ids(HttpServletRequest request) {
        List<String> ids = new ArrayList<>();
        String[] ticked = request.getParameterValues("bugs");
        if (ticked != null) {
            ids.addAll(List.of(ticked));
        }
        SortedMap<Integer, String> rows = new TreeMap<>();
        for (Map.Entry<String, String[]> e : request.getParameterMap().entrySet()) {
            Matcher m = ROW_ID.matcher(e.getKey());
            if (m.matches() && e.getValue().length > 0) {
                rows.put(Integer.parseInt(m.group(1)), e.getValue()[0]);
            }
        }
        ids.addAll(rows.values());
        return ids;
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
                .collect(Collectors.toList());
        return sent.isEmpty() ? "view" : sent.size() == 1 ? sent.get(0) : null;
    }

    private String show(Model model, BulkPage page, List<String> errors) {
        model.addAttribute("page", page);
        model.addAttribute("errors", errors);
        model.addAttribute("sourcePageField", forms.sourcePage(PATH));
        List<String> selects = new ArrayList<>();
        for (int row = 0; row < page.getLines().size(); row++) {
            for (String field : List.of("component", "owner", "priority")) {
                selects.add(BulkSave.fieldName(row, field));
            }
        }
        model.addAttribute("fieldsPresentField", forms.fieldsPresent(selects));
        return "bugzooky/bulk-bugs";
    }
}
