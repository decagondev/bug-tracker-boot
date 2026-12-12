package com.legacytonew.bugzooky.web.mvc.bugs;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;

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
 * posts to {@code MultiBug.action} ({@link MultiBugController} since W3.S8), which shows the list again
 * with its errors when Bulk Edit fails (BHV-019, BHV-051). Confirmations Stripes saved before a redirect
 * (BHV-012) are read from Stripes.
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
        return show(request, model, List.of(), false);
    }

    /**
     * The list with Bulk Edit's errors (HTML, escaped where they quote what was typed); its boxes are
     * flagged when an id was wrong, and the ones the request named stay ticked, as Stripes showed them.
     */
    String show(HttpServletRequest request, Model model, List<String> errors, boolean flagBoxes) {
        String[] named = request.getParameterValues(BULK_EDIT_FIELD);
        Set<String> selected = named == null ? Set.of() : Arrays.stream(named).collect(Collectors.toSet());
        List<Row> rows = bugs.findAll().stream()
                .map(bug -> new Row(bug, selected.contains(String.valueOf(bug.getId()))))
                .collect(Collectors.toList());
        model.addAttribute("rows", rows);
        model.addAttribute("messages", forms.messages(request));
        model.addAttribute("errors", errors);
        model.addAttribute("bulkEditHasErrors", flagBoxes);
        model.addAttribute("sourcePageField", forms.sourcePage(PATH));
        model.addAttribute("fieldsPresentField", forms.fieldsPresent(List.of(BULK_EDIT_FIELD)));
        return "bugzooky/bug-list";
    }

    /**
     * No page posts here (DEV-021): 405. Not the BadRequestPage: Stripes' DynamicMappingFilter turns any
     * error status from Spring into an error page.
     */
    @PostMapping(PATH)
    public String post() throws HttpRequestMethodNotSupportedException {
        throw new HttpRequestMethodNotSupportedException("POST", java.util.List.of("GET", "HEAD"));
    }
}
