package net.sourceforge.stripes.examples.bugzooky.biz;

import java.util.List;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.application.BugService;
import net.sourceforge.stripes.controller.StripesFilter;
import org.springframework.web.context.support.WebApplicationContextUtils;

/**
 * Maintains an in memory list of bugs in the system.
 *
 * <p>Since W2.S4 this is only a read-only window onto {@link BugService}, which holds the one copy of the
 * data. It stays because the JSPs create it with {@code <jsp:useBean>} and the type converters call it;
 * both go when their pages are replaced. It must be used during a Stripes request.
 *
 * @author Tim Fennell
 */
public class BugManager {

    private final BugService service = WebApplicationContextUtils
            .getRequiredWebApplicationContext(StripesFilter.getConfiguration().getServletContext())
            .getBean(BugService.class);

    /** Gets the bug with the corresponding ID, or null if it does not exist. */
    public Bug getBug(int id) {
        return service.find(id).orElse(null);
    }

    /** Returns a sorted list of all bugs in the system. */
    public List<Bug> getAllBugs() {
        return service.findAll();
    }
}
