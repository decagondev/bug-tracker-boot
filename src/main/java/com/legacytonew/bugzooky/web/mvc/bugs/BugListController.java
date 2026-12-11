package com.legacytonew.bugzooky.web.mvc.bugs;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import javax.servlet.DispatcherType;
import javax.servlet.http.HttpServletRequest;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.web.mvc.LegacyForms;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.HttpRequestMethodNotSupportedException;

/**
 * The bug list (BHV-017), replacing {@code BugListActionBean} and {@code BugList.jsp} (W3.S4). Its form
 * still posts to Stripes' {@code MultiBug.action}, which forwards back here with its errors when Bulk
 * Edit fails (BHV-019, BHV-051); confirmations after a redirect (BHV-012) come the same way.
 */
@Controller
public class BugListController {

    public static final String PATH = "/bugzooky/BugList.action";
    static final String BULK_EDIT_FIELD = "bugs";

    private final BugService bugs;
    private final LegacyForms forms;

    public BugListController(BugService bugs, LegacyForms forms) {
        this.bugs = bugs;
        this.forms = forms;
    }

    /** One line of the list; a box stays ticked when the request named its bug, as Stripes did. */
    public record Row(Bug bug, boolean selected) {
    }

    @GetMapping(PATH)
    public String list(HttpServletRequest request, Model model) {
        String[] named = request.getParameterValues(BULK_EDIT_FIELD);
        Set<String> selected = named == null ? Set.of() : Arrays.stream(named).collect(Collectors.toSet());
        List<Row> rows = bugs.findAll().stream()
                .map(bug -> new Row(bug, selected.contains(String.valueOf(bug.getId()))))
                .collect(Collectors.toList());
        model.addAttribute("rows", rows);
        model.addAttribute("messages", forms.messages(request));
        model.addAttribute("errors", forms.errors(request));
        model.addAttribute("bulkEditHasErrors", forms.hasErrors(request, BULK_EDIT_FIELD));
        model.addAttribute("sourcePageField", forms.sourcePage(PATH));
        model.addAttribute("fieldsPresentField", forms.fieldsPresent(List.of(BULK_EDIT_FIELD)));
        return "bugzooky/bug-list";
    }

    /**
     * Stripes sends a failed Bulk Edit back here by forwarding its POST. Any other POST is refused with
     * 405, as no page posts here (DEV-021). Not the BadRequestPage: Stripes' DynamicMappingFilter turns
     * any error status from Spring into an error page.
     */
    @PostMapping(PATH)
    public String forwarded(HttpServletRequest request, Model model) throws HttpRequestMethodNotSupportedException {
        if (request.getDispatcherType() != DispatcherType.FORWARD) {
            throw new HttpRequestMethodNotSupportedException("POST", new String[] {"GET", "HEAD"});
        }
        return list(request, model);
    }
}
