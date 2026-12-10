package net.sourceforge.stripes.examples.bugzooky.biz;

import java.util.List;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.application.BugService;
import net.sourceforge.stripes.controller.StripesFilter;
import net.sourceforge.stripes.integration.spring.SpringBean;
import net.sourceforge.stripes.integration.spring.SpringHelper;

/**
 * Maintains an in memory list of bugs in the system.
 *
 * <p>Since W2.S4 this is only a read-only window onto {@link BugService}, which holds the one copy of the
 * data. Since W2.S5 it has just the listing a JSP reads through {@code <jsp:useBean>}; it goes with
 * the JSPs in Wave 3. It must be created during a Stripes request.
 *
 * @author Tim Fennell
 */
public class BugManager {

    @SpringBean
    private BugService service;

    public BugManager() {
        SpringHelper.injectBeans(this, StripesFilter.getConfiguration().getServletContext());
    }

    /** Returns a sorted list of all bugs in the system. */
    public List<Bug> getAllBugs() {
        return service.findAll();
    }
}
