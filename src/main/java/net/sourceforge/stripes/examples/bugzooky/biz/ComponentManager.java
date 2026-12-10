package net.sourceforge.stripes.examples.bugzooky.biz;

import java.util.List;

import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.components.application.ComponentService;
import net.sourceforge.stripes.controller.StripesFilter;
import net.sourceforge.stripes.integration.spring.SpringBean;
import net.sourceforge.stripes.integration.spring.SpringHelper;

/**
 * Maintains a list of components in an in memory "database".
 *
 * <p>Since W2.S4 this is only a read-only window onto {@link ComponentService}, which holds the one copy of the
 * data. Since W2.S5 it has just the listing a JSP reads through {@code <jsp:useBean>}; it goes with
 * the JSPs in Wave 3. It must be created during a Stripes request.
 *
 * @author Tim Fennell
 */
public class ComponentManager {

    @SpringBean
    private ComponentService service;

    public ComponentManager() {
        SpringHelper.injectBeans(this, StripesFilter.getConfiguration().getServletContext());
    }

    /** Returns a sorted list of all components in the system. */
    public List<Component> getAllComponents() {
        return service.findAll();
    }
}
