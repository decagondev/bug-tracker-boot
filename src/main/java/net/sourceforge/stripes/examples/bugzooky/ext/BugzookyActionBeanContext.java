package net.sourceforge.stripes.examples.bugzooky.ext;

import net.sourceforge.stripes.action.ActionBeanContext;
import com.legacytonew.bugzooky.people.domain.Person;

/**
 * ActionBeanContext subclass for the Bugzooky application that manages where values
 * like the logged in user are stored.
 *
 * @author Tim Fennell
 */
public class BugzookyActionBeanContext extends ActionBeanContext {

    /** Sets the currently logged in user. */
    public void setUser(Person currentUser) {
        getRequest().getSession().setAttribute("user", currentUser);
    }
}
