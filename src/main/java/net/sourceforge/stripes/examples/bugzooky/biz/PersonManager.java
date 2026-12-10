package net.sourceforge.stripes.examples.bugzooky.biz;

import java.util.List;

import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.people.application.PersonService;
import net.sourceforge.stripes.controller.StripesFilter;
import org.springframework.web.context.support.WebApplicationContextUtils;

/**
 * Manager class that is used to access a "database" of people that is tracked in memory.
 *
 * <p>Since W2.S4 this is only a read-only window onto {@link PersonService}, which holds the one copy of the
 * data. It stays because the JSPs create it with {@code <jsp:useBean>} and the type converters call it;
 * both go when their pages are replaced. It must be used during a Stripes request.
 */
public class PersonManager {

    private final PersonService service = WebApplicationContextUtils
            .getRequiredWebApplicationContext(StripesFilter.getConfiguration().getServletContext())
            .getBean(PersonService.class);

    /** Gets the person with the corresponding ID, or null if it does not exist. */
    public Person getPerson(int id) {
        return service.find(id).orElse(null);
    }

    /** Returns a sorted list of all people in the system. */
    public List<Person> getAllPeople() {
        return service.findAll();
    }
}
