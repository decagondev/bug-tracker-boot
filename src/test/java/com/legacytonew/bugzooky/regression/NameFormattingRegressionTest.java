package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import net.sourceforge.stripes.examples.bugzooky.ext.PersonFormatter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * BUG-032: the legacy {@code PersonFormatter} fed names to {@code Matcher.appendReplacement} unquoted,
 * so a "$" in a name threw and a "\" vanished. The welcome line uses it on every page.
 */
class NameFormattingRegressionTest extends BugzookyWebTest {

    @Autowired
    PersonService people;

    @Test
    void BUG032_everyPageWelcomesAPersonWithADollarInTheirName() {
        people.save(new Person("cash", "cash", "Ca$h", "Back\\slash", "c@example.com"));
        assertThat(loginAs("cash", "cash").status()).isEqualTo(302);

        for (String path : List.of("/bugzooky/BugList.action", "/bugzooky/SingleBug.action", "/bugzooky/MultiBug.action",
                "/bugzooky/AdministerComponents.action")) {
            Page page = web.get(path);
            assertThat(page.status()).as(path).isEqualTo(200);
            assertThat(page.doc().select("#loginInfo").text()).as(path).isEqualTo("Welcome: Ca$h Back\\slash | Logout");
        }
    }

    @Test
    void BUG032_theFormatterWritesNamesAsTheyAre() {
        PersonFormatter formatter = new PersonFormatter();
        formatter.setFormatType("full");
        formatter.setFormatPattern("%F %L (%U, %E)");

        assertThat(formatter.format(new Person("$1", "p", "${x}", "\\", "a$b@c.tv"))).isEqualTo("${x} \\ ($1, a$b@c.tv)");
    }
}
