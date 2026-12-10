package net.sourceforge.stripes.examples.bugzooky.biz;

import java.util.List;

import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.components.application.ComponentService;
import net.sourceforge.stripes.controller.StripesFilter;
import org.springframework.web.context.support.WebApplicationContextUtils;

/**
 * Maintains a list of components in an in memory "database".
 *
 * <p>Since W2.S4 this is only a read-only window onto {@link ComponentService}, which holds the one copy of the
 * data. It stays because the JSPs create it with {@code <jsp:useBean>} and the type converters call it;
 * both go when their pages are replaced. It must be used during a Stripes request.
 *
 * @author Tim Fennell
 */
public class ComponentManager {

    private final ComponentService service = WebApplicationContextUtils
            .getRequiredWebApplicationContext(StripesFilter.getConfiguration().getServletContext())
            .getBean(ComponentService.class);

    /** Gets the component with the corresponding ID, or null if it does not exist. */
    public Component getComponent(int id) {
        return service.find(id).orElse(null);
    }

    /** Returns a sorted list of all components in the system. */
    public List<Component> getAllComponents() {
        return service.findAll();
    }
}
