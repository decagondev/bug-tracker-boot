package net.sourceforge.stripes.examples.bugzooky;

import java.util.List;

import net.sourceforge.stripes.action.DefaultHandler;
import net.sourceforge.stripes.action.DontBind;
import net.sourceforge.stripes.action.ForwardResolution;
import net.sourceforge.stripes.action.Resolution;
import net.sourceforge.stripes.action.UrlBinding;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.components.application.ComponentService;
import net.sourceforge.stripes.integration.spring.SpringBean;
import net.sourceforge.stripes.validation.Validate;
import net.sourceforge.stripes.validation.ValidateNestedProperties;

/**
 * Manages the administration of Components, from the Administer Bugzooky page. Receives a List
 * of Components, which may include a new component and persists the changes. Also receives an
 * Array of IDs for components that are to be deleted, and deletes those.
 * <p>
 * Since W3.S9 Spring's {@code AdministerController} answers every request at this address and saves the
 * form, so the bean's {@code save} handler and its list's setter (Stripes binds through the getter, which
 * now always loads the list), which could no longer be reached, are gone. The bean stays only
 * because {@code AdministerBugzooky.jsp}, still shown after a failed people save, uses it; W3.S10 retires
 * both.
 *
 * @author Tim Fennell
 */
@UrlBinding( "/bugzooky/AdministerComponents.action")
public class AdministerComponentsActionBean extends BugzookyActionBean {
    @SpringBean
    private ComponentService componentService;

    private int[] deleteIds;

    @ValidateNestedProperties ({
        @Validate(field="name", required=true, minlength=3, maxlength=25)
    })
    private List<Component> components;

    public int[] getDeleteIds() { return deleteIds; }
    public void setDeleteIds(int[] deleteIds) { this.deleteIds = deleteIds; }

    /**
     * If no list of components is set and we're not handling the "save" event then populate the
     * list of components and return it.
     */
    public List<Component> getComponents() {
        if (components == null && !"save".equals(getContext().getEventName())) {
            components = componentService.findAll();
        }

        return components;
    }

    @DefaultHandler
    @DontBind
    public Resolution view() {
        return new ForwardResolution("/bugzooky/AdministerBugzooky.jsp");
    }
}
